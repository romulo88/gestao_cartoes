package com.cartoesgestao.cartao;

import com.cartoesgestao.cartao.dto.ProximasFaturas;
import com.cartoesgestao.compra.ParcelaRepository;
import com.cartoesgestao.compra.RegraFatura;
import com.cartoesgestao.dashboard.dto.TotalAgrupado;
import com.cartoesgestao.recorrencia.Recorrencia;
import com.cartoesgestao.recorrencia.RecorrenciaRepository;
import com.cartoesgestao.recorrencia.RegraRecorrencia;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Gráfico "próximas faturas" de cada cartão: 4 consultas para todos os cartões. */
@Service
public class ProximasFaturasService {

    static final int MESES = 12;

    private final CartaoRepository cartaoRepository;
    private final ParcelaRepository parcelaRepository;
    private final RecorrenciaRepository recorrenciaRepository;

    public ProximasFaturasService(
            CartaoRepository cartaoRepository, ParcelaRepository parcelaRepository, RecorrenciaRepository recorrenciaRepository) {
        this.cartaoRepository = cartaoRepository;
        this.parcelaRepository = parcelaRepository;
        this.recorrenciaRepository = recorrenciaRepository;
    }

    @Transactional(readOnly = true)
    public List<ProximasFaturas> doUsuario(Integer usuarioId) {
        List<Cartao> cartoes = cartaoRepository.findByUsuarioIdOrderByNomeAsc(usuarioId);
        if (cartoes.isEmpty()) return List.of();

        LocalDate hoje = LocalDate.now();
        Map<Integer, YearMonth> desde = new HashMap<>();
        for (Cartao c : cartoes) {
            desde.put(c.getId(), RegraFatura.primeiraNaoVencida(hoje, c.getDiaFechamento(), c.getDiaVencimento()));
        }
        YearMonth menor = desde.values().stream().min(Comparator.naturalOrder()).orElseThrow();

        // Uma consulta para todos os cartões, sem fim: o comprometido conta tudo o que falta.
        Map<Integer, Map<YearMonth, BigDecimal>> totais = new HashMap<>();
        for (TotalAgrupado t : parcelaRepository.totaisPorCartaoEMes(usuarioId, menor.atDay(1), LocalDate.of(2200, 1, 1))) {
            YearMonth m = YearMonth.from(t.competencia());
            YearMonth d = desde.get(t.chave());
            if (d != null && !m.isBefore(d)) totais.computeIfAbsent(t.chave(), k -> new HashMap<>()).put(m, t.total());
        }

        // Parte fixa (seguro, assinatura) das mesmas parcelas.
        Map<Integer, Map<YearMonth, BigDecimal>> fixos = new HashMap<>();
        for (TotalAgrupado t : parcelaRepository.totaisFixosPorCartaoEMes(usuarioId, menor.atDay(1), LocalDate.of(2200, 1, 1))) {
            YearMonth m = YearMonth.from(t.competencia());
            YearMonth d = desde.get(t.chave());
            if (d != null && !m.isBefore(d)) fixos.computeIfAbsent(t.chave(), k -> new HashMap<>()).put(m, t.total());
        }

        Map<Integer, Map<YearMonth, BigDecimal>> previstos = new HashMap<>();
        for (Recorrencia r : recorrenciaRepository.findByUsuarioIdAndAtivaTrue(usuarioId)) {
            Cartao c = r.getCartao();
            YearMonth d = desde.get(c.getId());
            if (d == null) continue;
            for (var p : RegraRecorrencia.previstas(
                    r.getProximaCobranca(), r.getPeriodicidade(), r.getDiaCobranca(), r.getDataFim(),
                    c.getDiaFechamento(), c.getDiaVencimento(), r.getValor(), r.getQtdParcelas(), d, d.plusMonths(MESES - 1))) {
                previstos.computeIfAbsent(c.getId(), k -> new HashMap<>()).merge(p.competencia(), p.valor(), BigDecimal::add);
            }
        }

        List<ProximasFaturas> lista = new ArrayList<>();
        for (Cartao c : cartoes) {
            YearMonth d = desde.get(c.getId());
            Map<YearMonth, BigDecimal> doCartao = totais.getOrDefault(c.getId(), Map.of());
            Map<YearMonth, BigDecimal> prev = previstos.getOrDefault(c.getId(), Map.of());
            Map<YearMonth, BigDecimal> fix = fixos.getOrDefault(c.getId(), Map.of());
            List<ProximasFaturas.Mes> meses = new ArrayList<>();
            int ultimoComValor = -1;
            for (int i = 0; i < MESES; i++) {
                YearMonth m = d.plusMonths(i);
                BigDecimal total = doCartao.getOrDefault(m, BigDecimal.ZERO);
                BigDecimal previsto = prev.getOrDefault(m, BigDecimal.ZERO);
                meses.add(new ProximasFaturas.Mes(m, total, fix.getOrDefault(m, BigDecimal.ZERO), previsto));
                if (total.signum() > 0 || previsto.signum() > 0) ultimoComValor = i;
            }
            int faturas = (int) doCartao.values().stream().filter(v -> v.signum() > 0).count();
            BigDecimal comprometido = doCartao.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal comprometidoFixo = fix.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            lista.add(new ProximasFaturas(c.getId(), d, comprometido, comprometidoFixo, faturas, meses.subList(0, ultimoComValor + 1)));
        }
        return lista;
    }
}
