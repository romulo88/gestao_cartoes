package com.cartoesgestao.compra;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Competência = mês em que a fatura VENCE (desde a V4). */
class RegraFaturaTest {

    @Test
    void venceNoMesmoMesDoFechamento() {
        // Fecha dia 6, vence dia 15: a fatura que fecha em 06/11 vence em 15/11 -> "novembro".
        assertEquals(YearMonth.of(2026, 11), RegraFatura.competenciaDaCompra(LocalDate.of(2026, 11, 5), 6, 15));
        assertEquals(LocalDate.of(2026, 11, 6), RegraFatura.dataFechamento(YearMonth.of(2026, 11), 6, 15));
        assertEquals(LocalDate.of(2026, 11, 15), RegraFatura.dataVencimento(YearMonth.of(2026, 11), 15));
    }

    @Test
    void compraNoDiaDoFechamentoVaiParaAProxima() {
        assertEquals(YearMonth.of(2026, 12), RegraFatura.competenciaDaCompra(LocalDate.of(2026, 11, 6), 6, 15));
        assertEquals(YearMonth.of(2027, 1), RegraFatura.competenciaDaCompra(LocalDate.of(2026, 12, 20), 6, 15));
    }

    @Test
    void venceNoMesSeguinteAoFechamento() {
        // Fecha dia 29, vence dia 7: a fatura que fecha em 29/11 vence em 07/12 -> "dezembro"
        // (até a V3 ela se chamava "novembro").
        assertEquals(YearMonth.of(2026, 12), RegraFatura.competenciaDaCompra(LocalDate.of(2026, 11, 20), 29, 7));
        assertEquals(LocalDate.of(2026, 11, 29), RegraFatura.dataFechamento(YearMonth.of(2026, 12), 29, 7));
        assertEquals(LocalDate.of(2026, 12, 7), RegraFatura.dataVencimento(YearMonth.of(2026, 12), 7));
        assertEquals(YearMonth.of(2026, 11), RegraFatura.mesDoFechamento(YearMonth.of(2026, 12), 29, 7));
    }

    @Test
    void diaAlemDoFimDoMesViraUltimoDia() {
        // Fecha dia 29, vence dia 7; fevereiro/2027 tem 28 dias.
        assertEquals(LocalDate.of(2027, 2, 28), RegraFatura.dataFechamento(YearMonth.of(2027, 3), 29, 7));
        assertEquals(YearMonth.of(2027, 3), RegraFatura.competenciaDaCompra(LocalDate.of(2027, 2, 27), 29, 7));
        assertEquals(YearMonth.of(2027, 4), RegraFatura.competenciaDaCompra(LocalDate.of(2027, 2, 28), 29, 7));
        assertEquals(LocalDate.of(2027, 2, 28), RegraFatura.dataVencimento(YearMonth.of(2027, 2), 31));
    }

    @Test
    void faturaAbertaEPrimeiraNaoVencida() {
        // Fecha dia 3, vence dia 10 (mesmo mês). Em 18/11 a de novembro já fechou E venceu.
        LocalDate hoje = LocalDate.of(2026, 11, 18);
        assertEquals(YearMonth.of(2026, 12), RegraFatura.faturaAberta(hoje, 3, 10));
        assertEquals(YearMonth.of(2026, 12), RegraFatura.primeiraNaoVencida(hoje, 3, 10));
        // Em 05/11 a de novembro fechou (03/11) mas ainda não venceu (10/11).
        assertEquals(YearMonth.of(2026, 11), RegraFatura.primeiraNaoVencida(LocalDate.of(2026, 11, 5), 3, 10));
        // Fecha 29, vence 7: em 30/11 a aberta é a que fecha em 29/12 e vence em 07/01.
        assertEquals(YearMonth.of(2027, 1), RegraFatura.faturaAberta(LocalDate.of(2026, 11, 30), 29, 7));
        assertEquals(YearMonth.of(2026, 12), RegraFatura.primeiraNaoVencida(LocalDate.of(2026, 11, 30), 29, 7));
    }

    @Test
    void dividirMandaASobraParaAPrimeira() {
        List<BigDecimal> v = RegraFatura.dividir(new BigDecimal("100.00"), 3);
        assertEquals(List.of(new BigDecimal("33.34"), new BigDecimal("33.33"), new BigDecimal("33.33")), v);
    }
}
