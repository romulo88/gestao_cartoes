package com.cartoesgestao.importacao;

import com.cartoesgestao.cartao.Cartao;
import com.cartoesgestao.cartao.CartaoService;
import com.cartoesgestao.categoria.CategoriaService;
import com.cartoesgestao.categoria.dto.SugestaoCategoriaResponse;
import com.cartoesgestao.common.InvalidRequestException;
import com.cartoesgestao.common.LimiteUsoException;
import com.cartoesgestao.compra.Compra;
import com.cartoesgestao.compra.CompraRepository;
import com.cartoesgestao.compra.RegraFatura;
import com.cartoesgestao.importacao.dto.ItemPrevia;
import com.cartoesgestao.importacao.dto.PreviaImportacao;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Importar a fatura passada em PDF: lê com a IA e monta a PRÉVIA (nada é gravado aqui). A pessoa
 * revisa e confirma; as compras escolhidas vão para {@code POST /api/compras/lote}.
 */
@Service
public class ImportacaoFaturaService {

    static final long MAX_BYTES = 8L * 1024 * 1024;

    private final LeitorFaturaIa leitor;
    private final CartaoService cartaoService;
    private final CategoriaService categoriaService;
    private final CompraRepository compraRepository;
    private final int maxPorDia;
    /** Leituras por usuário nas últimas 24 h (em memória: cada leitura custa na API; reiniciar zera). */
    private final Map<Integer, Deque<Instant>> usos = new ConcurrentHashMap<>();

    public ImportacaoFaturaService(
            LeitorFaturaIa leitor,
            CartaoService cartaoService,
            CategoriaService categoriaService,
            CompraRepository compraRepository,
            @Value("${app.ia.importacoes-por-dia}") int maxPorDia) {
        this.leitor = leitor;
        this.cartaoService = cartaoService;
        this.categoriaService = categoriaService;
        this.compraRepository = compraRepository;
        this.maxPorDia = maxPorDia;
    }

    public PreviaImportacao ler(Integer usuarioId, Integer cartaoId, MultipartFile arquivo, String senha) {
        Cartao cartao = cartaoService.buscar(usuarioId, cartaoId);
        // Abre antes de contar o uso: PDF com senha (ou senha errada) não gasta leitura da IA.
        byte[] pdf = AberturaPdf.semSenha(conferirPdf(arquivo), senha);
        registrarUso(usuarioId);
        FaturaLida lida = leitor.ler(pdf);

        LocalDate hoje = LocalDate.now();
        YearMonth competencia = RegraImportacao.competenciaDoVencimento(lida.vencimento());
        boolean detectada = competencia != null;
        if (!detectada) {
            // Sem vencimento no PDF: a última fatura já fechada do cartão.
            competencia = RegraFatura.faturaAberta(hoje, cartao.getDiaFechamento(), cartao.getDiaVencimento()).minusMonths(1);
        }

        List<Compra> existentes = compraRepository.findByCartaoIdAndUsuarioId(cartao.getId(), usuarioId);
        Map<String, Integer> categoriaPorDescricao = new HashMap<>();
        List<ItemPrevia> itens = new ArrayList<>();
        int creditos = 0;
        List<LinhaLida> linhas = lida.lancamentos() == null ? List.of() : lida.lancamentos();
        for (LinhaLida linha : linhas) {
            if (linha.credito() || linha.valor() <= 0) {
                creditos++;
                continue;
            }
            String descricao = linha.descricao() == null ? "" : linha.descricao().trim();
            if (descricao.isEmpty()) descricao = "Compra importada";
            if (descricao.length() > 160) descricao = descricao.substring(0, 160);
            RegraImportacao.Reconstruida r = RegraImportacao.reconstruir(linha, competencia);
            boolean duplicada = existentes.stream().anyMatch(c ->
                    RegraImportacao.mesmaCompra(r, c.getQtdParcelas(), c.getValorTotal(), c.getDataCompra()));
            Integer categoriaId = categoriaPorDescricao.computeIfAbsent(descricao.toLowerCase(), d -> {
                SugestaoCategoriaResponse s = categoriaService.sugerir(usuarioId, d);
                return s.categoria() == null ? null : s.categoria().id();
            });
            itens.add(new ItemPrevia(
                    r.dataCompra(), descricao, r.valorParcela(), r.parcelaAtual(), r.totalParcelas(), r.valorTotal(),
                    categoriaId, r.aVencer(), duplicada, r.aVencer() && !duplicada));
        }
        return new PreviaImportacao(competencia.toString(), detectada,
                RegraImportacao.lerData(lida.vencimento()), itens, creditos);
    }

    private static byte[] conferirPdf(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) throw new InvalidRequestException("Escolha o PDF da fatura");
        if (arquivo.getSize() > MAX_BYTES) throw new InvalidRequestException("Arquivo muito grande (máx. 8MB)");
        byte[] bytes;
        try {
            bytes = arquivo.getBytes();
        } catch (IOException e) {
            throw new InvalidRequestException("Não deu para ler o arquivo enviado");
        }
        // PDF de verdade começa com "%PDF" (não confia na extensão nem no Content-Type).
        if (bytes.length < 5 || bytes[0] != '%' || bytes[1] != 'P' || bytes[2] != 'D' || bytes[3] != 'F') {
            throw new InvalidRequestException("O arquivo não é um PDF");
        }
        return bytes;
    }

    private void registrarUso(Integer usuarioId) {
        Instant agora = Instant.now();
        Deque<Instant> fila = usos.computeIfAbsent(usuarioId, k -> new ArrayDeque<>());
        synchronized (fila) {
            while (!fila.isEmpty() && fila.peekFirst().isBefore(agora.minus(1, ChronoUnit.DAYS))) fila.pollFirst();
            if (fila.size() >= maxPorDia) {
                throw new LimiteUsoException("Limite de " + maxPorDia + " leituras de fatura por dia. Tente amanhã.");
            }
            fila.addLast(agora);
        }
    }
}
