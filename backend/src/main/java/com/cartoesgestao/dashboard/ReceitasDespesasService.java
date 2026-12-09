package com.cartoesgestao.dashboard;

import com.cartoesgestao.cartao.Cartao;
import com.cartoesgestao.cartao.CartaoService;
import com.cartoesgestao.compra.ParcelaRepository;
import com.cartoesgestao.conta.ContaService;
import com.cartoesgestao.conta.Transferencia;
import com.cartoesgestao.conta.TransferenciaRepository;
import com.cartoesgestao.conta.dto.ContaDtos.ContaResponse;
import com.cartoesgestao.dashboard.dto.ReceitasDespesasMes;
import com.cartoesgestao.dashboard.dto.ReceitasDespesasMes.Valor;
import com.cartoesgestao.dashboard.dto.TotalAgrupado;
import com.cartoesgestao.movimento.Movimento;
import com.cartoesgestao.movimento.MovimentoRecorrente;
import com.cartoesgestao.movimento.MovimentoRecorrenteRepository;
import com.cartoesgestao.movimento.MovimentoRepository;
import com.cartoesgestao.movimento.MovimentoService;
import com.cartoesgestao.movimento.TipoMovimento;
import com.cartoesgestao.orcamento.PagamentoFatura;
import com.cartoesgestao.orcamento.PagamentoFaturaRepository;
import com.cartoesgestao.orcamento.RegraOrcamento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gráfico "Receitas x Despesas" do painel: dos últimos meses (desde o início do controle) até
 * {@link #MESES_A_FRENTE} meses à frente. Mesma visão de caixa do Orçamento - só as contas do
 * dia a dia (corrente + dinheiro); transferência entre elas some, e a que vai para poupança ou
 * investimento aparece como "guardado" (não é gasto). Decisões do Romulo em 09/12.
 */
@Service
public class ReceitasDespesasService {

    static final int MESES_ATRAS = 5;
    static final int MESES_A_FRENTE = 3;

    /** Acumulador de um mês. */
    private static final class Mes {
        BigDecimal[] receitas = zeros(), fixas = zeros(), faturas = zeros(), debito = zeros(), guardado = zeros();

        private static BigDecimal[] zeros() {
            return new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO};
        }

        static void somar(BigDecimal[] alvo, boolean realizado, BigDecimal valor) {
            int i = realizado ? 0 : 1;
            alvo[i] = alvo[i].add(valor);
        }

        static Valor valor(BigDecimal[] v) {
            return new Valor(v[0], v[1]);
        }
    }

    private final CartaoService cartaoService;
    private final ContaService contaService;
    private final MovimentoService movimentoService;
    private final MovimentoRepository movimentoRepository;
    private final MovimentoRecorrenteRepository recorrenteRepository;
    private final PagamentoFaturaRepository pagamentoRepository;
    private final ParcelaRepository parcelaRepository;
    private final TransferenciaRepository transferenciaRepository;

    public ReceitasDespesasService(
            CartaoService cartaoService,
            ContaService contaService,
            MovimentoService movimentoService,
            MovimentoRepository movimentoRepository,
            MovimentoRecorrenteRepository recorrenteRepository,
            PagamentoFaturaRepository pagamentoRepository,
            ParcelaRepository parcelaRepository,
            TransferenciaRepository transferenciaRepository) {
        this.cartaoService = cartaoService;
        this.contaService = contaService;
        this.movimentoService = movimentoService;
        this.movimentoRepository = movimentoRepository;
        this.recorrenteRepository = recorrenteRepository;
        this.pagamentoRepository = pagamentoRepository;
        this.parcelaRepository = parcelaRepository;
        this.transferenciaRepository = transferenciaRepository;
    }

    @Transactional
    public List<ReceitasDespesasMes> meses(Integer usuarioId) {
        movimentoService.gerarDoUsuario(usuarioId); // mesmos meses de conta fixa que o Orçamento vê

        LocalDate hoje = LocalDate.now();
        YearMonth atual = YearMonth.from(hoje);
        List<ContaResponse> contas = contaService.listar(usuarioId);
        Set<Integer> diaADia = contas.stream().filter(c -> c.tipo().diaADia()).map(ContaResponse::id).collect(Collectors.toSet());
        LocalDate inicioControle = contas.stream().map(ContaResponse::dataSaldoInicial).filter(d -> d != null)
                .min(Comparator.naturalOrder()).orElse(null);

        YearMonth primeiro = atual.minusMonths(MESES_ATRAS);
        if (inicioControle != null && YearMonth.from(inicioControle).isAfter(primeiro)) primeiro = YearMonth.from(inicioControle);
        if (primeiro.isAfter(atual)) primeiro = atual;
        YearMonth ultimo = atual.plusMonths(MESES_A_FRENTE);
        LocalDate de = primeiro.atDay(1);
        LocalDate ate = ultimo.atEndOfMonth();

        Map<YearMonth, Mes> meses = new LinkedHashMap<>();
        for (YearMonth m = primeiro; !m.isAfter(ultimo); m = m.plusMonths(1)) meses.put(m, new Mes());

        // Receitas e despesas efetivadas (pela data do pagamento; data futura = agendado).
        for (Movimento mv : movimentoRepository.pagosDoUsuario(usuarioId, de, ate)) {
            if (!doDiaADia(mv.getConta() == null ? null : mv.getConta().getId(), diaADia)) continue;
            somarMovimento(meses.get(YearMonth.from(mv.getPagoEm())), mv, !mv.getPagoEm().isAfter(hoje));
        }
        // Pendentes (contas fixas a pagar/receber) do mês atual em diante, pelo vencimento.
        for (Movimento mv : movimentoRepository.pendentes(usuarioId, atual.atDay(1), ate)) {
            if (!doDiaADia(mv.getConta() == null ? null : mv.getConta().getId(), diaADia)) continue;
            somarMovimento(meses.get(YearMonth.from(mv.getVencimento())), mv, false);
        }
        // Contas fixas dos meses que ainda não foram gerados (o gerador só cria o atual e o seguinte).
        for (MovimentoRecorrente r : recorrenteRepository.findByUsuarioIdOrderByAtivaDescTipoAscDescricaoAsc(usuarioId)) {
            if (!Boolean.TRUE.equals(r.getAtiva())) continue;
            if (!doDiaADia(r.getConta() == null ? null : r.getConta().getId(), diaADia)) continue;
            List<YearMonth> faltam = RegraOrcamento.mesesAGerar(
                    YearMonth.from(r.getInicio()), r.getFim() == null ? null : YearMonth.from(r.getFim()),
                    r.getGeradoAte() == null ? null : YearMonth.from(r.getGeradoAte()), atual, ultimo);
            for (YearMonth m : faltam) {
                Mes mes = meses.get(m);
                if (mes == null) continue;
                Mes.somar(r.getTipo() == TipoMovimento.RECEITA ? mes.receitas : mes.fixas, false, r.getValor());
            }
        }

        // Faturas pagas: pela data do pagamento.
        Set<String> pagas = new HashSet<>();
        for (PagamentoFatura p : pagamentoRepository.doPeriodo(usuarioId, de, ultimo.atDay(1))) {
            pagas.add(p.getCartao().getId() + "|" + YearMonth.from(p.getCompetencia()));
        }
        for (PagamentoFatura p : pagamentoRepository.pagosNoPeriodo(usuarioId, de, ate)) {
            pagas.add(p.getCartao().getId() + "|" + YearMonth.from(p.getCompetencia()));
            Mes mes = meses.get(YearMonth.from(p.getDataPagamento()));
            if (mes != null) Mes.somar(mes.faturas, !p.getDataPagamento().isAfter(hoje), p.getValor());
        }
        // Faturas sem pagamento, do mês atual em diante, no mês do vencimento (= competência).
        // Vencida antes do início do controle = paga fora do sistema (mesma regra do Orçamento).
        Map<Integer, Integer> diaVencimento = cartaoService.todos(usuarioId).stream()
                .collect(Collectors.toMap(Cartao::getId, c -> c.getDiaVencimento().intValue()));
        for (TotalAgrupado t : parcelaRepository.totaisPorCartaoEMes(usuarioId, atual.atDay(1), ultimo.atDay(1))) {
            YearMonth m = YearMonth.from(t.competencia());
            if (pagas.contains(t.chave() + "|" + m)) continue;
            Integer dia = diaVencimento.get(t.chave());
            if (inicioControle != null && dia != null && RegraOrcamento.vencimentoNoMes(m, dia).isBefore(inicioControle)) continue;
            Mes mes = meses.get(m);
            if (mes != null) Mes.somar(mes.faturas, false, t.total());
        }

        // Guardado: das correntes para poupança/investimento (+) e de volta (-).
        for (Transferencia t : transferenciaRepository.doUsuario(usuarioId, de, ate)) {
            boolean saiDoDia = diaADia.contains(t.getOrigem().getId());
            boolean entraNoDia = diaADia.contains(t.getDestino().getId());
            if (saiDoDia == entraNoDia) continue; // entre correntes (ou entre reservas): não muda nada
            Mes mes = meses.get(YearMonth.from(t.getData()));
            if (mes != null) Mes.somar(mes.guardado, !t.getData().isAfter(hoje), saiDoDia ? t.getValor() : t.getValor().negate());
        }

        List<ReceitasDespesasMes> lista = new ArrayList<>();
        meses.forEach((m, v) -> lista.add(new ReceitasDespesasMes(m, Mes.valor(v.receitas), Mes.valor(v.fixas),
                Mes.valor(v.faturas), Mes.valor(v.debito), Mes.valor(v.guardado))));
        return lista;
    }

    private static void somarMovimento(Mes mes, Movimento mv, boolean realizado) {
        if (mes == null) return;
        BigDecimal[] alvo = mv.getTipo() == TipoMovimento.RECEITA ? mes.receitas
                : mv.getRecorrenteId() != null ? mes.fixas : mes.debito;
        Mes.somar(alvo, realizado, mv.getValor());
    }

    /** Sem conta (pendente antigo) conta como dia a dia, igual ao saldo previsto do Orçamento. */
    private static boolean doDiaADia(Integer contaId, Set<Integer> diaADia) {
        return contaId == null || diaADia.contains(contaId);
    }
}
