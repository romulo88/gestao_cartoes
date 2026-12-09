package com.cartoesgestao.lancamento;

import com.cartoesgestao.common.InvalidRequestException;
import com.cartoesgestao.common.PaginaResponse;
import com.cartoesgestao.compra.Compra;
import com.cartoesgestao.compra.CompraRepository;
import com.cartoesgestao.compra.CompraService;
import com.cartoesgestao.compra.dto.CompraResponse;
import com.cartoesgestao.compra.dto.Ref;
import com.cartoesgestao.conta.Conta;
import com.cartoesgestao.conta.Transferencia;
import com.cartoesgestao.conta.TransferenciaRepository;
import com.cartoesgestao.lancamento.LancamentoResponse.TipoLancamento;
import com.cartoesgestao.lancamento.LancamentoResponse.TransferenciaItem;
import com.cartoesgestao.movimento.Movimento;
import com.cartoesgestao.movimento.MovimentoRepository;
import com.cartoesgestao.movimento.dto.MovimentoDtos.MovimentoResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lista de Lançamentos: compras no cartão (pela data da compra), despesas no débito/Pix (despesas
 * avulsas, pela data) e transferências, juntas e da mais recente para a mais antiga. As três fontes
 * são filtradas no banco; a junção e a página são feitas em memória (poucas centenas por usuário).
 */
@Service
public class LancamentoService {

    static final int TAMANHO_PAGINA = 30;
    private static final LocalDate SEM_INICIO = LocalDate.of(1900, 1, 1);
    private static final LocalDate SEM_FIM = LocalDate.of(9999, 12, 31);

    /** Item ainda leve (sem montar a resposta): só o necessário para ordenar. */
    private record Chave(LocalDate data, LocalDateTime criadoEm, int id, Supplier<LancamentoResponse> montar) {
    }

    private final CompraService compraService;
    private final CompraRepository compraRepository;
    private final MovimentoRepository movimentoRepository;
    private final TransferenciaRepository transferenciaRepository;

    public LancamentoService(
            CompraService compraService,
            CompraRepository compraRepository,
            MovimentoRepository movimentoRepository,
            TransferenciaRepository transferenciaRepository) {
        this.compraService = compraService;
        this.compraRepository = compraRepository;
        this.movimentoRepository = movimentoRepository;
        this.transferenciaRepository = transferenciaRepository;
    }

    /**
     * @param tipo nulo = todos. Escolher um cartão (ou "só com parcelas a vencer") deixa só compras;
     *             escolher uma categoria tira as transferências (não têm categoria).
     */
    @Transactional(readOnly = true)
    public PaginaResponse<LancamentoResponse> listar(
            Integer usuarioId, TipoLancamento tipo, Integer cartaoId, Integer categoriaId, String busca,
            boolean somenteEmAberto, LocalDate de, LocalDate ate, int pagina) {
        if (de != null && ate != null && ate.isBefore(de)) {
            throw new InvalidRequestException("A data final é anterior à inicial");
        }
        boolean soCartao = cartaoId != null || somenteEmAberto;
        boolean cartao = tipo == null || tipo == TipoLancamento.CARTAO;
        boolean debito = (tipo == null || tipo == TipoLancamento.DEBITO) && !soCartao;
        boolean transferencia = (tipo == null || tipo == TipoLancamento.TRANSFERENCIA) && !soCartao && categoriaId == null;

        LocalDate hoje = LocalDate.now();
        LocalDate desde = de != null ? de : SEM_INICIO;
        LocalDate ateData = ate != null ? ate : SEM_FIM;
        String padrao = busca == null || busca.isBlank() ? "%" : "%" + busca.trim().toLowerCase(Locale.ROOT) + "%";
        List<Chave> chaves = new ArrayList<>();

        if (cartao) {
            for (Compra c : compraRepository.findAll(compraService.especificacao(
                    usuarioId, cartaoId, categoriaId, busca, somenteEmAberto, false, de, ate, hoje))) {
                chaves.add(new Chave(c.getDataCompra(), c.getCreatedAt(), c.getId(),
                        () -> new LancamentoResponse(TipoLancamento.CARTAO, c.getDataCompra(), CompraResponse.de(c, hoje), null, null)));
            }
        }
        if (debito) {
            for (Movimento m : movimentoRepository.despesasAvulsas(usuarioId, desde, ateData, categoriaId == null, categoriaId, padrao)) {
                chaves.add(new Chave(m.getVencimento(), m.getCreatedAt(), m.getId(),
                        () -> new LancamentoResponse(TipoLancamento.DEBITO, m.getVencimento(), null,
                                MovimentoResponse.de(m, hoje, null), null)));
            }
        }
        if (transferencia) {
            for (Transferencia t : transferenciaRepository.paraLista(usuarioId, desde, ateData, padrao)) {
                chaves.add(new Chave(t.getData(), t.getCreatedAt(), t.getId(),
                        () -> new LancamentoResponse(TipoLancamento.TRANSFERENCIA, t.getData(), null, null,
                                new TransferenciaItem(t.getId(), t.getDescricao(), t.getValor(), t.getData(),
                                        ref(t.getOrigem()), ref(t.getDestino())))));
            }
        }

        chaves.sort(Comparator.comparing(Chave::data)
                .thenComparing(Chave::criadoEm, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparingInt(Chave::id)
                .reversed());
        int total = chaves.size();
        int totalPaginas = (total + TAMANHO_PAGINA - 1) / TAMANHO_PAGINA;
        int p = Math.max(pagina, 0);
        List<LancamentoResponse> itens = chaves.stream()
                .skip((long) p * TAMANHO_PAGINA)
                .limit(TAMANHO_PAGINA)
                .map(k -> k.montar().get())
                .toList();
        return new PaginaResponse<>(itens, p, totalPaginas, total);
    }

    private static Ref ref(Conta c) {
        return new Ref(c.getId(), c.getNome(), c.getCor());
    }
}
