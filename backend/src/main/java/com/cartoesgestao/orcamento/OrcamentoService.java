package com.cartoesgestao.orcamento;

import com.cartoesgestao.cartao.Cartao;
import com.cartoesgestao.cartao.CartaoService;
import com.cartoesgestao.common.InvalidRequestException;
import com.cartoesgestao.common.ResourceNotFoundException;
import com.cartoesgestao.compra.Compra;
import com.cartoesgestao.compra.Parcela;
import com.cartoesgestao.compra.ParcelaRepository;
import com.cartoesgestao.compra.RegraFatura;
import com.cartoesgestao.compra.dto.Ref;
import com.cartoesgestao.conta.Conta;
import com.cartoesgestao.conta.ContaService;
import com.cartoesgestao.conta.dto.ContaDtos.ContaResponse;
import com.cartoesgestao.dashboard.dto.TotalAgrupado;
import com.cartoesgestao.movimento.Movimento;
import com.cartoesgestao.movimento.MovimentoRepository;
import com.cartoesgestao.movimento.MovimentoService;
import com.cartoesgestao.movimento.TipoMovimento;
import com.cartoesgestao.movimento.dto.MovimentoDtos.MovimentoResponse;
import com.cartoesgestao.orcamento.dto.OrcamentoDtos.FaturaOrcamento;
import com.cartoesgestao.orcamento.dto.OrcamentoDtos.FaturaPainel;
import com.cartoesgestao.orcamento.dto.OrcamentoDtos.FixaCartao;
import com.cartoesgestao.orcamento.dto.OrcamentoDtos.PainelOrcamento;
import com.cartoesgestao.orcamento.dto.OrcamentoDtos.ProximoMesPainel;
import com.cartoesgestao.recorrencia.Recorrencia;
import com.cartoesgestao.recorrencia.RecorrenciaRepository;
import com.cartoesgestao.recorrencia.RegraRecorrencia;
import java.util.Comparator;
import com.cartoesgestao.orcamento.dto.OrcamentoDtos.OrcamentoResponse;
import com.cartoesgestao.orcamento.dto.OrcamentoDtos.PagamentoInfo;
import com.cartoesgestao.orcamento.dto.OrcamentoDtos.PagarFaturaRequest;
import com.cartoesgestao.orcamento.dto.OrcamentoDtos.Resumo;
import com.cartoesgestao.orcamento.dto.OrcamentoDtos.ResumoMesPainel;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tela do mês: receitas, despesas e faturas (previsto x realizado), saldo de hoje e previsto.
 * Sem dupla contagem: aqui o cartão entra pela FATURA (caixa); as compras ficam para a análise
 * por categoria do painel.
 */
@Service
public class OrcamentoService {

    private final ContaService contaService;
    private final MovimentoService movimentoService;
    private final MovimentoRepository movimentoRepository;
    private final CartaoService cartaoService;
    private final ParcelaRepository parcelaRepository;
    private final PagamentoFaturaRepository pagamentoRepository;
    private final RecorrenciaRepository recorrenciaRepository;

    public OrcamentoService(
            ContaService contaService,
            MovimentoService movimentoService,
            MovimentoRepository movimentoRepository,
            CartaoService cartaoService,
            ParcelaRepository parcelaRepository,
            PagamentoFaturaRepository pagamentoRepository,
            RecorrenciaRepository recorrenciaRepository) {
        this.recorrenciaRepository = recorrenciaRepository;
        this.contaService = contaService;
        this.movimentoService = movimentoService;
        this.movimentoRepository = movimentoRepository;
        this.cartaoService = cartaoService;
        this.parcelaRepository = parcelaRepository;
        this.pagamentoRepository = pagamentoRepository;
    }

    /** Fatura de um cartão num mês, sem pagamento registrado ainda (ou com). */
    private record FaturaCalc(Cartao cartao, YearMonth competencia, BigDecimal total, PagamentoFatura pagamento) {

        LocalDate vencimento() {
            return RegraFatura.dataVencimento(competencia, cartao.getDiaVencimento());
        }
    }

    @Transactional
    public OrcamentoResponse doMes(Integer usuarioId, YearMonth mes) {
        // Garante que as contas fixas do mês atual e do seguinte já viraram movimento.
        movimentoService.gerarDoUsuario(usuarioId);

        LocalDate hoje = LocalDate.now();
        LocalDate de = mes.atDay(1);
        LocalDate fim = mes.atEndOfMonth();

        List<ContaResponse> contas = contaService.listar(usuarioId);
        // Início do controle e conta padrão saem da lista já carregada (antes eram 2 consultas
        // a mais): mesma regra de ContaRepository.inicioDoControle e findByUsuarioIdAndPadraoTrue.
        LocalDate inicio = contas.stream().map(ContaResponse::dataSaldoInicial).filter(d -> d != null)
                .min(Comparator.naturalOrder()).orElse(null);
        Ref padrao = contas.stream().filter(ContaResponse::padrao).findFirst()
                .map(c -> new Ref(c.id(), c.nome(), c.cor())).orElse(null);
        // Saldo do orçamento = só contas do dia a dia (corrente + dinheiro); poupança e
        // investimento são reserva e ficam fora (pedido do Romulo, 22/11).
        Set<Integer> diaADia = contas.stream().filter(c -> c.tipo().diaADia()).map(ContaResponse::id).collect(Collectors.toSet());
        BigDecimal saldoHoje = soma(contas.stream().filter(c -> diaADia.contains(c.id())).map(ContaResponse::saldo).toList());

        List<MovimentoResponse> receitas = new ArrayList<>();
        List<MovimentoResponse> despesas = new ArrayList<>();
        for (Movimento m : movimentoRepository.doPeriodo(usuarioId, de, fim)) {
            MovimentoResponse r = MovimentoResponse.de(m, hoje, inicio);
            (m.getTipo() == TipoMovimento.RECEITA ? receitas : despesas).add(r);
        }

        // Uma busca de faturas só: o mês da tela e, com contas, do início do controle até o mês
        // seguinte ao de hoje (atrasados / próximos 7 dias / saldo previsto). Antes eram duas.
        YearMonth mesHoje = YearMonth.from(hoje);
        YearMonth mesInicio = inicio != null ? YearMonth.from(inicio) : null;
        // Faturas sem pagamento do início do controle até o mês seguinte ao de hoje (vence em 7 dias).
        YearMonth ateFaturas = mes.isAfter(mesHoje.plusMonths(1)) ? mes : mesHoje.plusMonths(1);
        List<FaturaCalc> todasFaturas = inicio == null ? faturas(usuarioId, mes, mes)
                : faturas(usuarioId, mesInicio.isBefore(mes) ? mesInicio : mes, ateFaturas.isAfter(mes) ? ateFaturas : mes);

        List<FaturaOrcamento> faturas = new ArrayList<>();
        for (FaturaCalc f : todasFaturas) {
            if (!f.competencia().equals(mes)) continue;
            Cartao c = f.cartao();
            Ref sugerida = c.getContaPagamento() != null ? ref(c.getContaPagamento()) : padrao;
            PagamentoFatura p = f.pagamento();
            faturas.add(new FaturaOrcamento(
                    new Ref(c.getId(), c.getNome(), c.getCor()),
                    mes,
                    RegraFatura.dataFechamento(mes, c.getDiaFechamento(), c.getDiaVencimento()),
                    f.vencimento(),
                    f.total(),
                    hoje.isBefore(RegraFatura.dataFechamento(mes, c.getDiaFechamento(), c.getDiaVencimento())),
                    RegraOrcamento.situacao(f.vencimento(), p != null, hoje, inicio),
                    p == null ? null : new PagamentoInfo(p.getId(), p.getValor(), p.getDataPagamento(), ref(p.getConta())),
                    sugerida));
        }

        BigDecimal receitasPrevisto = soma(receitas.stream().map(MovimentoResponse::valor).toList());
        // Realizado = já efetivado até hoje (avulso com data futura é agendado, ainda não conta).
        BigDecimal receitasRealizado = soma(receitas.stream().filter(r -> efetivado(r, hoje)).map(MovimentoResponse::valor).toList());
        // "Despesas + faturas" = despesas FIXAS (contas fixas) + faturas. Débito/Pix avulso é gasto do
        // dia a dia (fica em Lançamentos) e já está no saldo das contas; o saldo previsto parte desse
        // saldo, então tirar o avulso daqui não muda o previsto. Decisão do Romulo (09/12).
        List<MovimentoResponse> despesasFixas = despesas.stream().filter(d -> d.recorrenteId() != null).toList();
        BigDecimal despesasPrevisto = soma(despesasFixas.stream().map(MovimentoResponse::valor).toList())
                .add(soma(faturas.stream().map(f -> f.pagamento() != null ? f.pagamento().valor() : f.total()).toList()));
        BigDecimal despesasRealizado = soma(despesasFixas.stream().filter(d -> efetivado(d, hoje)).map(MovimentoResponse::valor).toList())
                .add(soma(faturas.stream().filter(f -> f.pagamento() != null).map(f -> f.pagamento().valor()).toList()));

        Resumo atrasados = new Resumo(0, BigDecimal.ZERO);
        Resumo proximos = new Resumo(0, BigDecimal.ZERO);
        BigDecimal saldoPrevisto = null;
        if (inicio != null) {
            List<FaturaCalc> semPagamento = todasFaturas.stream()
                    .filter(f -> !f.competencia().isBefore(mesInicio) && !f.competencia().isAfter(ateFaturas))
                    .filter(f -> f.pagamento() == null && !f.vencimento().isBefore(inicio))
                    .toList();

            // Uma busca de pendentes só (até o mais longe dos dois cortes), filtrada abaixo.
            LocalDate em7 = hoje.plusDays(7);
            List<Movimento> pendentes = movimentoRepository.pendentes(usuarioId, inicio, em7.isAfter(fim) ? em7 : fim);

            List<BigDecimal> valoresAtrasados = new ArrayList<>();
            List<BigDecimal> valoresProximos = new ArrayList<>();
            for (Movimento m : pendentes) {
                if (m.getTipo() != TipoMovimento.DESPESA || m.getVencimento().isAfter(em7)) continue;
                (m.getVencimento().isBefore(hoje) ? valoresAtrasados : valoresProximos).add(m.getValor());
            }
            for (FaturaCalc f : semPagamento) {
                if (f.vencimento().isBefore(hoje)) valoresAtrasados.add(f.total());
                else if (!f.vencimento().isAfter(em7)) valoresProximos.add(f.total());
            }
            atrasados = new Resumo(valoresAtrasados.size(), soma(valoresAtrasados));
            proximos = new Resumo(valoresProximos.size(), soma(valoresProximos));

            // Saldo no fim do mês: o que já está nas contas até lá + o que ainda vai entrar/sair.
            saldoPrevisto = soma(contaService.saldosEm(usuarioId, fim).entrySet().stream()
                    .filter(e -> diaADia.contains(e.getKey())).map(Map.Entry::getValue).toList());
            if (!fim.isBefore(hoje)) {
                for (Movimento m : pendentes) {
                    if (m.getVencimento().isAfter(fim)) continue;
                    // Pendente marcado para sair/entrar numa poupança ou investimento não mexe aqui.
                    if (m.getConta() != null && !diaADia.contains(m.getConta().getId())) continue;
                    saldoPrevisto = m.getTipo() == TipoMovimento.RECEITA
                            ? saldoPrevisto.add(m.getValor())
                            : saldoPrevisto.subtract(m.getValor());
                }
                for (FaturaCalc f : semPagamento) {
                    if (!f.vencimento().isAfter(fim)) saldoPrevisto = saldoPrevisto.subtract(f.total());
                }
            }
        }

        List<FixaCartao> fixas = fixasNoCartao(usuarioId, mes);
        return new OrcamentoResponse(mes, hoje, contas, saldoHoje, saldoPrevisto, receitas, despesas, faturas,
                receitasPrevisto, receitasRealizado, despesasPrevisto, despesasRealizado, atrasados, proximos, inicio,
                fixas, soma(fixas.stream().map(FixaCartao::valor).toList()));
    }

    /**
     * Cards do painel: despesas de contas fixas do mês de hoje e o que já se deve no seguinte.
     * Mesmos valores do Orçamento desses meses, sem saldos, atrasados nem fixas no cartão.
     */
    @Transactional
    public PainelOrcamento painel(Integer usuarioId) {
        movimentoService.gerarDoUsuario(usuarioId);

        LocalDate hoje = LocalDate.now();
        List<ContaResponse> contas = contaService.listar(usuarioId);
        // Mesma regra de doMes (e de ContaRepository.inicioDoControle), sem consulta a mais.
        LocalDate inicio = contas.stream().map(ContaResponse::dataSaldoInicial).filter(d -> d != null)
                .min(Comparator.naturalOrder()).orElse(null);
        YearMonth atual = YearMonth.from(hoje);
        YearMonth proximo = atual.plusMonths(1);

        List<MovimentoResponse> fixasAtual = new ArrayList<>();
        List<MovimentoResponse> despesasProximo = new ArrayList<>();
        BigDecimal receitasProximo = BigDecimal.ZERO;
        for (Movimento m : movimentoRepository.doPeriodo(usuarioId, atual.atDay(1), proximo.atEndOfMonth())) {
            boolean doProximo = YearMonth.from(m.getVencimento()).equals(proximo);
            if (m.getTipo() == TipoMovimento.RECEITA) {
                if (doProximo && m.getValor() != null) receitasProximo = receitasProximo.add(m.getValor());
            } else if (doProximo) {
                despesasProximo.add(MovimentoResponse.de(m, hoje, inicio));
            } else if (m.getRecorrenteId() != null) {
                fixasAtual.add(MovimentoResponse.de(m, hoje, inicio));
            }
        }

        List<FaturaPainel> faturas = new ArrayList<>();
        for (FaturaCalc f : faturas(usuarioId, proximo, proximo)) {
            Cartao c = f.cartao();
            PagamentoFatura p = f.pagamento();
            faturas.add(new FaturaPainel(
                    refCartao(c),
                    f.total(),
                    hoje.isBefore(RegraFatura.dataFechamento(proximo, c.getDiaFechamento(), c.getDiaVencimento())),
                    p == null ? null : new PagamentoInfo(p.getId(), p.getValor(), p.getDataPagamento(), ref(p.getConta()))));
        }
        return new PainelOrcamento(atual, fixasAtual, new ProximoMesPainel(proximo, despesasProximo, faturas, receitasProximo),
                inicio == null ? null : resumoDoMes(usuarioId, contas, inicio, hoje, fixasAtual));
    }

    /** Destaque do painel: ver {@link ResumoMesPainel}. Mesmas regras do saldo previsto de doMes. */
    private ResumoMesPainel resumoDoMes(Integer usuarioId, List<ContaResponse> contas, LocalDate inicio, LocalDate hoje,
            List<MovimentoResponse> fixasAtual) {
        YearMonth atual = YearMonth.from(hoje);
        LocalDate fim = atual.atEndOfMonth();
        Set<Integer> diaADia = contas.stream().filter(c -> c.tipo().diaADia()).map(ContaResponse::id).collect(Collectors.toSet());
        BigDecimal saldoHoje = soma(contas.stream().filter(c -> diaADia.contains(c.id())).map(ContaResponse::saldo).toList());
        BigDecimal saldoFim = soma(contaService.saldosEm(usuarioId, fim).entrySet().stream()
                .filter(e -> diaADia.contains(e.getKey())).map(Map.Entry::getValue).toList());

        BigDecimal entra = BigDecimal.ZERO;
        BigDecimal saiDespesas = BigDecimal.ZERO;
        for (Movimento m : movimentoRepository.pendentes(usuarioId, inicio, fim)) {
            if (m.getValor() == null) continue;
            // Pendente marcado para sair/entrar numa poupança ou investimento não mexe aqui.
            if (m.getConta() != null && !diaADia.contains(m.getConta().getId())) continue;
            if (m.getTipo() == TipoMovimento.RECEITA) entra = entra.add(m.getValor());
            else saiDespesas = saiDespesas.add(m.getValor());
        }

        BigDecimal saiFaturas = BigDecimal.ZERO;
        BigDecimal faturasDoMes = BigDecimal.ZERO;
        BigDecimal faturasPagas = BigDecimal.ZERO;
        YearMonth mesInicio = YearMonth.from(inicio);
        for (FaturaCalc f : faturas(usuarioId, mesInicio.isBefore(atual) ? mesInicio : atual, atual)) {
            PagamentoFatura p = f.pagamento();
            if (p == null && !f.vencimento().isBefore(inicio) && !f.vencimento().isAfter(fim)) saiFaturas = saiFaturas.add(f.total());
            if (f.competencia().equals(atual)) {
                faturasDoMes = faturasDoMes.add(p != null ? p.getValor() : f.total());
                if (p != null) faturasPagas = faturasPagas.add(p.getValor());
            }
        }

        BigDecimal contasDoMes = soma(fixasAtual.stream().map(MovimentoResponse::valor).toList()).add(faturasDoMes);
        BigDecimal contasPagas = soma(fixasAtual.stream().filter(d -> efetivado(d, hoje)).map(MovimentoResponse::valor).toList())
                .add(faturasPagas);
        return new ResumoMesPainel(saldoHoje, entra, saiDespesas, saiFaturas,
                saldoFim.add(entra).subtract(saiDespesas).subtract(saiFaturas), contasDoMes, contasPagas);
    }

    /**
     * Despesas fixas nas faturas do mês: parcelas de compras fixas (ou de recorrências fixas) e,
     * para meses à frente, as cobranças de recorrências fixas que ainda não viraram compra.
     */
    private List<FixaCartao> fixasNoCartao(Integer usuarioId, YearMonth mes) {
        List<FixaCartao> lista = new ArrayList<>();
        for (Parcela p : parcelaRepository.fixasDaFatura(usuarioId, mes.atDay(1))) {
            Compra c = p.getCompra();
            lista.add(new FixaCartao(c.getId(), c.getRecorrenciaId(), c.getDescricao(), refCartao(c.getCartao()),
                    p.getNumero(), c.getQtdParcelas(), p.getValor(), false));
        }
        for (Recorrencia r : recorrenciaRepository.findByUsuarioIdAndAtivaTrue(usuarioId)) {
            if (!r.getFixa()) continue;
            for (var p : RegraRecorrencia.previstas(
                    r.getProximaCobranca(), r.getPeriodicidade(), r.getDiaCobranca(), r.getDataFim(),
                    r.getCartao().getDiaFechamento(), r.getCartao().getDiaVencimento(), r.getValor(), r.getQtdParcelas(), mes, mes)) {
                lista.add(new FixaCartao(null, r.getId(), r.getDescricao(), refCartao(r.getCartao()),
                        p.numero(), p.qtdParcelas(), p.valor(), true));
            }
        }
        lista.sort(Comparator.comparing(FixaCartao::valor).reversed());
        return lista;
    }

    private static Ref refCartao(Cartao c) {
        return new Ref(c.getId(), c.getNome(), c.getCor());
    }

    /** Faturas (com valor ou com pagamento) de todos os cartões, de {@code de} a {@code ate}. */
    private List<FaturaCalc> faturas(Integer usuarioId, YearMonth de, YearMonth ate) {
        Map<String, BigDecimal> totais = new HashMap<>();
        for (TotalAgrupado t : parcelaRepository.totaisPorCartaoEMes(usuarioId, de.atDay(1), ate.atDay(1))) {
            totais.put(t.chave() + "|" + YearMonth.from(t.competencia()), t.total());
        }
        Map<String, PagamentoFatura> pagamentos = new HashMap<>();
        for (PagamentoFatura p : pagamentoRepository.doPeriodo(usuarioId, de.atDay(1), ate.atDay(1))) {
            pagamentos.put(p.getCartao().getId() + "|" + YearMonth.from(p.getCompetencia()), p);
        }
        List<FaturaCalc> lista = new ArrayList<>();
        for (Cartao c : cartaoService.todos(usuarioId)) {
            for (YearMonth m = de; !m.isAfter(ate); m = m.plusMonths(1)) {
                String chave = c.getId() + "|" + m;
                BigDecimal total = totais.getOrDefault(chave, BigDecimal.ZERO);
                PagamentoFatura p = pagamentos.get(chave);
                if (total.signum() > 0 || p != null) lista.add(new FaturaCalc(c, m, total, p));
            }
        }
        return lista;
    }

    // ---------- Pagamento de fatura ----------

    /** Registra (ou corrige) o pagamento da fatura do cartão no mês. */
    @Transactional
    public void pagarFatura(Integer usuarioId, Integer cartaoId, YearMonth mes, PagarFaturaRequest req) {
        Cartao cartao = cartaoService.buscar(usuarioId, cartaoId);
        Conta conta = req.contaId() != null ? contaService.buscar(usuarioId, req.contaId())
                : cartao.getContaPagamento() != null ? cartao.getContaPagamento()
                : contaService.padrao(usuarioId).orElseThrow(
                        () -> new InvalidRequestException("Cadastre uma conta (em Contas) para registrar o pagamento"));
        BigDecimal valor = req.valor();
        if (valor == null) {
            valor = parcelaRepository.totaisPorCartaoEMes(usuarioId, mes.atDay(1), mes.atDay(1)).stream()
                    .filter(t -> t.chave().equals(cartaoId))
                    .map(TotalAgrupado::total)
                    .findFirst()
                    .orElseThrow(() -> new InvalidRequestException("Essa fatura está zerada: informe o valor pago"));
        }
        PagamentoFatura p = pagamentoRepository.findByCartaoIdAndCompetencia(cartaoId, mes.atDay(1)).orElseGet(() -> {
            PagamentoFatura novo = new PagamentoFatura();
            novo.setUsuarioId(usuarioId);
            novo.setCartao(cartao);
            novo.setCompetencia(mes.atDay(1));
            return novo;
        });
        p.setConta(conta);
        p.setValor(valor);
        p.setDataPagamento(req.data());
        pagamentoRepository.save(p);
    }

    @Transactional
    public void desfazerPagamentoFatura(Integer usuarioId, Integer cartaoId, YearMonth mes) {
        cartaoService.buscar(usuarioId, cartaoId);
        pagamentoRepository.delete(pagamentoRepository.findByCartaoIdAndCompetencia(cartaoId, mes.atDay(1))
                .orElseThrow(() -> new ResourceNotFoundException("Essa fatura não tem pagamento registrado")));
    }

    private static Ref ref(Conta c) {
        return new Ref(c.getId(), c.getNome(), c.getCor());
    }

    private static boolean efetivado(MovimentoResponse m, LocalDate hoje) {
        return m.pagoEm() != null && !m.pagoEm().isAfter(hoje);
    }

    private static BigDecimal soma(java.util.Collection<BigDecimal> valores) {
        return valores.stream().filter(v -> v != null).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
