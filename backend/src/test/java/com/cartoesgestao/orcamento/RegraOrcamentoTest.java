package com.cartoesgestao.orcamento;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cartoesgestao.orcamento.RegraOrcamento.Situacao;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;

class RegraOrcamentoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 15);
    private static final LocalDate INICIO = LocalDate.of(2026, 12, 1);

    @Test
    void situacao() {
        assertEquals(Situacao.PAGO, RegraOrcamento.situacao(LocalDate.of(2026, 12, 10), true, HOJE, INICIO));
        assertEquals(Situacao.PENDENTE, RegraOrcamento.situacao(HOJE, false, HOJE, INICIO));
        assertEquals(Situacao.ATRASADO, RegraOrcamento.situacao(LocalDate.of(2026, 12, 10), false, HOJE, INICIO));
        // Venceu antes de o controle começar: não é atraso.
        assertEquals(Situacao.ANTERIOR, RegraOrcamento.situacao(LocalDate.of(2026, 11, 10), false, HOJE, INICIO));
        // Sem nenhuma conta: nada é atraso.
        assertEquals(Situacao.ANTERIOR, RegraOrcamento.situacao(LocalDate.of(2026, 12, 10), false, HOJE, null));
    }

    @Test
    void primeiraGeracaoComecaNoMesAtualSemRetroativo() {
        assertEquals(List.of(YearMonth.of(2026, 12), YearMonth.of(2027, 1)), RegraOrcamento.mesesAGerar(
                YearMonth.of(2026, 6), null, null, YearMonth.of(2026, 12), YearMonth.of(2027, 1)));
    }

    @Test
    void inicioNoFuturo() {
        assertEquals(List.of(YearMonth.of(2027, 1)), RegraOrcamento.mesesAGerar(
                YearMonth.of(2027, 1), null, null, YearMonth.of(2026, 12), YearMonth.of(2027, 1)));
        assertEquals(List.of(), RegraOrcamento.mesesAGerar(
                YearMonth.of(2027, 3), null, null, YearMonth.of(2026, 12), YearMonth.of(2027, 1)));
    }

    @Test
    void cadaMesUmaVezSo() {
        // Já gerou até janeiro: virando para janeiro, só falta fevereiro.
        assertEquals(List.of(YearMonth.of(2027, 2)), RegraOrcamento.mesesAGerar(
                YearMonth.of(2026, 12), null, YearMonth.of(2027, 1), YearMonth.of(2027, 1), YearMonth.of(2027, 2)));
        assertEquals(List.of(), RegraOrcamento.mesesAGerar(
                YearMonth.of(2026, 12), null, YearMonth.of(2027, 1), YearMonth.of(2026, 12), YearMonth.of(2027, 1)));
    }

    @Test
    void respeitaOFim() {
        assertEquals(List.of(YearMonth.of(2026, 12)), RegraOrcamento.mesesAGerar(
                YearMonth.of(2026, 1), YearMonth.of(2026, 12), null, YearMonth.of(2026, 12), YearMonth.of(2027, 1)));
    }

    @Test
    void vencimentoNoMes() {
        assertEquals(LocalDate.of(2027, 2, 28), RegraOrcamento.vencimentoNoMes(YearMonth.of(2027, 2), 31));
        assertEquals(LocalDate.of(2026, 12, 10), RegraOrcamento.vencimentoNoMes(YearMonth.of(2026, 12), 10));
    }
}
