package com.cartoesgestao.conta;

import com.cartoesgestao.common.ConflictException;
import com.cartoesgestao.common.InvalidRequestException;
import com.cartoesgestao.common.ResourceNotFoundException;
import com.cartoesgestao.conta.dto.ContaDtos.AjusteRequest;
import com.cartoesgestao.conta.dto.ContaDtos.ContaRequest;
import com.cartoesgestao.conta.dto.ContaDtos.ContaResponse;
import com.cartoesgestao.conta.dto.ContaDtos.ExtratoResponse;
import com.cartoesgestao.conta.dto.ContaDtos.LinhaExtrato;
import com.cartoesgestao.conta.dto.ContaDtos.TipoLinha;
import com.cartoesgestao.conta.dto.ContaDtos.TransferenciaRequest;
import com.cartoesgestao.movimento.Movimento;
import com.cartoesgestao.movimento.MovimentoRepository;
import com.cartoesgestao.movimento.TipoMovimento;
import com.cartoesgestao.orcamento.PagamentoFatura;
import com.cartoesgestao.orcamento.PagamentoFaturaRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContaService {

    private final ContaRepository repository;
    private final TransferenciaRepository transferenciaRepository;
    private final AjusteSaldoRepository ajusteRepository;
    private final MovimentoRepository movimentoRepository;
    private final PagamentoFaturaRepository pagamentoFaturaRepository;

    public ContaService(
            ContaRepository repository,
            TransferenciaRepository transferenciaRepository,
            AjusteSaldoRepository ajusteRepository,
            MovimentoRepository movimentoRepository,
            PagamentoFaturaRepository pagamentoFaturaRepository) {
        this.repository = repository;
        this.transferenciaRepository = transferenciaRepository;
        this.ajusteRepository = ajusteRepository;
        this.movimentoRepository = movimentoRepository;
        this.pagamentoFaturaRepository = pagamentoFaturaRepository;
    }

    // ---------- Saldo ----------

    /** Saldo de cada conta do usuário no fim do dia {@code data}. */
    @Transactional(readOnly = true)
    public Map<Integer, BigDecimal> saldosEm(Integer usuarioId, LocalDate data) {
        Map<Integer, BigDecimal> saldos = new HashMap<>();
        for (Object[] l : repository.saldos(usuarioId, data)) {
            saldos.put(((Number) l[0]).intValue(), (BigDecimal) l[1]);
        }
        return saldos;
    }

    @Transactional(readOnly = true)
    public List<ContaResponse> listar(Integer usuarioId) {
        Map<Integer, BigDecimal> saldos = saldosEm(usuarioId, LocalDate.now());
        return repository.findByUsuarioIdOrderByAtivaDescNomeAsc(usuarioId).stream()
                .map(c -> ContaResponse.de(c, saldos.getOrDefault(c.getId(), c.getSaldoInicial())))
                .toList();
    }

    @Transactional(readOnly = true)
    public Conta buscar(Integer usuarioId, Integer id) {
        return repository.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada"));
    }

    @Transactional(readOnly = true)
    public Optional<Conta> padrao(Integer usuarioId) {
        return repository.findByUsuarioIdAndPadraoTrue(usuarioId);
    }

    /** Ver {@link #inicioDoControle(List)}. */
    @Transactional(readOnly = true)
    public LocalDate inicioDoControle(Integer usuarioId) {
        return inicioDoControle(listar(usuarioId));
    }

    /**
     * Data a partir da qual o orçamento é controlado (menor saldo inicial): antes dela nada fica
     * "atrasado". A Carteira automática sem uso não conta - ela nasce no cadastro, antes de a
     * pessoa informar os bancos. Nulo = ainda sem contas.
     */
    public static LocalDate inicioDoControle(List<ContaResponse> contas) {
        return contas.stream()
                .filter(c -> !c.carteiraSemUso() && c.dataSaldoInicial() != null)
                .map(ContaResponse::dataSaldoInicial)
                .min(Comparator.naturalOrder())
                .orElse(null);
    }

    /** Teto de contas por usuário (ativas e inativas: as inativas guardam o histórico). Decisão do
     * Romulo; quem já tinha mais fica com elas. */
    static final int MAX_POR_USUARIO = 10;

    // ---------- CRUD ----------

    /** Conta "Carteira" (dinheiro em espécie) de toda conta nova, zerada. Não é a padrão. */
    @Transactional
    public void criarCarteira(Integer usuarioId) {
        Conta c = new Conta();
        c.setUsuarioId(usuarioId);
        c.setNome("Carteira");
        c.setTipo(TipoConta.DINHEIRO);
        c.setSaldoInicial(BigDecimal.ZERO);
        c.setDataSaldoInicial(LocalDate.now());
        c.setCor("#1baf7a");
        repository.save(c);
    }

    /** A primeira conta já nasce padrão (a Carteira automática não conta como primeira). */
    @Transactional
    public ContaResponse criar(Integer usuarioId, ContaRequest req) {
        long existentes = repository.countByUsuarioId(usuarioId);
        if (existentes >= MAX_POR_USUARIO) {
            throw new InvalidRequestException("Limite de " + MAX_POR_USUARIO + " contas. Exclua alguma ou reaproveite uma que não usa mais (dá para renomear).");
        }
        if (repository.existsByUsuarioIdAndNomeIgnoreCase(usuarioId, req.nome().trim())) {
            throw new ConflictException("Você já tem uma conta com esse nome");
        }
        boolean primeira = listar(usuarioId).stream().allMatch(c -> c.carteiraSemUso() && !c.padrao());
        boolean padrao = primeira || Boolean.TRUE.equals(req.padrao());
        // Antes de carregar/criar a entidade: o update em massa limpa o contexto.
        if (padrao) repository.limparPadrao(usuarioId);
        Conta c = new Conta();
        c.setUsuarioId(usuarioId);
        aplicar(c, req);
        c.setPadrao(padrao);
        repository.saveAndFlush(c);
        return ContaResponse.de(c, saldosEm(usuarioId, LocalDate.now()).get(c.getId()));
    }

    @Transactional
    public ContaResponse atualizar(Integer usuarioId, Integer id, ContaRequest req) {
        Conta antes = buscar(usuarioId, id);
        boolean seguiriaCarteira = req.tipo() == TipoConta.DINHEIRO && !Boolean.FALSE.equals(req.ativa());
        if (!seguiriaCarteira && unicaCarteira(antes)) throw carteiraObrigatoria();
        if (repository.existsByUsuarioIdAndNomeIgnoreCaseAndIdNot(usuarioId, req.nome().trim(), id)) {
            throw new ConflictException("Você já tem uma conta com esse nome");
        }
        boolean padrao = Boolean.TRUE.equals(req.padrao());
        if (padrao) repository.limparPadrao(usuarioId);
        Conta c = buscar(usuarioId, id);
        aplicar(c, req);
        c.setPadrao(padrao);
        repository.saveAndFlush(c);
        return ContaResponse.de(c, saldosEm(usuarioId, LocalDate.now()).get(c.getId()));
    }

    /**
     * Única conta DINHEIRO ativa do usuário: não pode ser excluída, desativada nem mudar de tipo.
     * Decisão do Romulo: dinheiro vivo também é para ser controlado. Uma segunda carteira pode sair.
     */
    private boolean unicaCarteira(Conta conta) {
        return conta.getTipo() == TipoConta.DINHEIRO && conta.getAtiva()
                && repository.findByUsuarioIdOrderByAtivaDescNomeAsc(conta.getUsuarioId()).stream()
                        .noneMatch(c -> !c.getId().equals(conta.getId()) && c.getTipo() == TipoConta.DINHEIRO && c.getAtiva());
    }

    private static ConflictException carteiraObrigatoria() {
        return new ConflictException("A Carteira controla o dinheiro em espécie e não pode ser excluída, desativada nem mudar de tipo.");
    }

    /** Só sem histórico; com pagamentos/transferências, o caminho é desativar. */
    @Transactional
    public void excluir(Integer usuarioId, Integer id) {
        Conta c = buscar(usuarioId, id);
        if (unicaCarteira(c)) throw carteiraObrigatoria();
        if (repository.temHistorico(id)) {
            throw new ConflictException("Essa conta já tem pagamentos ou transferências. Desative-a em vez de excluir.");
        }
        repository.delete(c);
    }

    private void aplicar(Conta c, ContaRequest req) {
        c.setNome(req.nome().trim());
        c.setTipo(req.tipo());
        c.setTitular(req.titular() == null || req.titular().isBlank() ? null : req.titular().trim());
        c.setSaldoInicial(req.saldoInicial());
        c.setDataSaldoInicial(req.dataSaldoInicial());
        c.setCor(req.cor() != null ? req.cor() : "#2a78d6");
        c.setAtiva(req.ativa() == null || req.ativa());
    }

    // ---------- Transferência ----------

    @Transactional
    public void transferir(Integer usuarioId, TransferenciaRequest req) {
        if (req.contaOrigemId().equals(req.contaDestinoId())) {
            throw new InvalidRequestException("Escolha contas diferentes para origem e destino");
        }
        Transferencia t = new Transferencia();
        t.setUsuarioId(usuarioId);
        t.setOrigem(buscar(usuarioId, req.contaOrigemId()));
        t.setDestino(buscar(usuarioId, req.contaDestinoId()));
        t.setValor(req.valor());
        t.setData(req.data());
        t.setDescricao(req.descricao() == null || req.descricao().isBlank() ? null : req.descricao().trim());
        transferenciaRepository.save(t);
    }

    @Transactional
    public void excluirTransferencia(Integer usuarioId, Integer id) {
        transferenciaRepository.delete(transferenciaRepository.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Transferência não encontrada")));
    }

    // ---------- Ajuste de saldo ----------

    /** Grava a diferença entre o que o banco diz e o saldo calculado no fim do dia. */
    @Transactional
    public void ajustar(Integer usuarioId, Integer contaId, AjusteRequest req) {
        Conta c = buscar(usuarioId, contaId);
        if (req.data().isBefore(c.getDataSaldoInicial())) {
            throw new InvalidRequestException("A data do ajuste não pode ser antes do saldo inicial da conta");
        }
        BigDecimal calculado = saldosEm(usuarioId, req.data()).get(contaId);
        BigDecimal diferenca = req.saldoInformado().subtract(calculado);
        if (diferenca.signum() == 0) {
            throw new InvalidRequestException("O saldo já está batendo, não há o que ajustar");
        }
        AjusteSaldo a = new AjusteSaldo();
        a.setUsuarioId(usuarioId);
        a.setConta(c);
        a.setData(req.data());
        a.setSaldoInformado(req.saldoInformado());
        a.setDiferenca(diferenca);
        ajusteRepository.save(a);
    }

    @Transactional
    public void excluirAjuste(Integer usuarioId, Integer id) {
        ajusteRepository.delete(ajusteRepository.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Ajuste não encontrado")));
    }

    // ---------- Extrato ----------

    /** Tudo o que mexeu no saldo da conta no mês, com o saldo linha a linha. */
    @Transactional(readOnly = true)
    public ExtratoResponse extrato(Integer usuarioId, Integer contaId, YearMonth mes) {
        Conta c = buscar(usuarioId, contaId);
        LocalDate de = mes.atDay(1);
        LocalDate ate = mes.atEndOfMonth();
        LocalDate inicio = c.getDataSaldoInicial();

        List<LinhaExtrato> brutas = new ArrayList<>();
        BigDecimal saldoAnterior = BigDecimal.ZERO;
        if (inicio.isBefore(de)) {
            saldoAnterior = saldosEm(usuarioId, de.minusDays(1)).get(contaId);
        } else if (!inicio.isAfter(ate)) {
            brutas.add(new LinhaExtrato(TipoLinha.SALDO_INICIAL, null, inicio, "Saldo inicial", null, c.getSaldoInicial(), null));
        }

        // O que veio antes do saldo inicial não conta (igual ao cálculo do saldo).
        LocalDate desde = inicio.isAfter(de) ? inicio : de;
        if (!desde.isAfter(ate)) {
            for (Movimento m : movimentoRepository.pagosDaConta(contaId, desde, ate)) {
                boolean receita = m.getTipo() == TipoMovimento.RECEITA;
                brutas.add(new LinhaExtrato(receita ? TipoLinha.RECEITA : TipoLinha.DESPESA, m.getId(), m.getPagoEm(),
                        m.getDescricao(), m.getCategoria() == null ? null : m.getCategoria().getNome(),
                        receita ? m.getValor() : m.getValor().negate(), null));
            }
            for (PagamentoFatura p : pagamentoFaturaRepository.daConta(contaId, desde, ate)) {
                brutas.add(new LinhaExtrato(TipoLinha.FATURA, p.getId(), p.getDataPagamento(),
                        "Fatura " + p.getCartao().getNome(), null, p.getValor().negate(), null));
            }
            for (Transferencia t : transferenciaRepository.daConta(contaId, desde, ate)) {
                boolean entrada = t.getDestino().getId().equals(contaId);
                String outra = entrada ? t.getOrigem().getNome() : t.getDestino().getNome();
                brutas.add(new LinhaExtrato(
                        entrada ? TipoLinha.TRANSFERENCIA_ENTRADA : TipoLinha.TRANSFERENCIA_SAIDA, t.getId(), t.getData(),
                        t.getDescricao() != null ? t.getDescricao() : (entrada ? "Transferência de " : "Transferência para ") + outra,
                        outra, entrada ? t.getValor() : t.getValor().negate(), null));
            }
            for (AjusteSaldo a : ajusteRepository.findByContaIdAndDataBetween(contaId, desde, ate)) {
                brutas.add(new LinhaExtrato(TipoLinha.AJUSTE, a.getId(), a.getData(), "Ajuste de saldo",
                        "banco: " + a.getSaldoInformado(), a.getDiferenca(), null));
            }
        }

        // Saldo inicial primeiro no dia; ajuste por último (ele "fecha" o dia com o valor do banco).
        brutas.sort(Comparator.comparing(LinhaExtrato::data).thenComparing(l -> ordem(l.tipo())));
        List<LinhaExtrato> linhas = new ArrayList<>(brutas.size());
        BigDecimal saldo = saldoAnterior;
        for (LinhaExtrato l : brutas) {
            saldo = saldo.add(l.valor());
            linhas.add(new LinhaExtrato(l.tipo(), l.id(), l.data(), l.descricao(), l.detalhe(), l.valor(), saldo));
        }
        BigDecimal saldoHoje = saldosEm(usuarioId, LocalDate.now()).get(contaId);
        return new ExtratoResponse(ContaResponse.de(c, saldoHoje), mes, saldoAnterior, linhas, saldo);
    }

    private static int ordem(TipoLinha t) {
        return switch (t) {
            case SALDO_INICIAL -> 0;
            case AJUSTE -> 9;
            default -> 5;
        };
    }
}
