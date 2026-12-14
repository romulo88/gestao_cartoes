package com.cartoesgestao.importacao;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;

class RegraImportacaoTest {

    private static final YearMonth MAIO = YearMonth.of(2026, 5);

    @Test
    void parceladaViraCompraInteiraComPrimeiraFaturaAntes() {
        var r = RegraImportacao.reconstruir(new LinhaLida("2026-03-02", "LOJA", 100.0, 3, 10, false), MAIO);
        assertEquals(10, r.totalParcelas());
        assertEquals(3, r.parcelaAtual());
        assertEquals(new BigDecimal("100.00"), r.valorParcela());
        assertEquals(new BigDecimal("1000.00"), r.valorTotal());
        assertEquals(YearMonth.of(2026, 3), r.primeiraFatura());
        assertEquals(LocalDate.of(2026, 3, 2), r.dataCompra());
        assertTrue(r.aVencer());
    }

    @Test
    void ultimaParcelaEAVistaNaoFicamAVencer() {
        assertFalse(RegraImportacao.reconstruir(new LinhaLida("2025-12-10", "X", 50, 6, 6, false), MAIO).aVencer());
        var vista = RegraImportacao.reconstruir(new LinhaLida("2026-04-20", "X", 35.9, 0, 0, false), MAIO);
        assertEquals(1, vista.totalParcelas());
        assertEquals(MAIO, vista.primeiraFatura());
        assertFalse(vista.aVencer());
    }

    @Test
    void valoresForaDoEsperadoSaoAjustados() {
        // Parcela maior que o total, valor negativo, data inválida.
        var r = RegraImportacao.reconstruir(new LinhaLida("02/03", "X", -10.005, 12, 10, false), MAIO);
        assertEquals(10, r.parcelaAtual());
        assertEquals(new BigDecimal("10.01"), r.valorParcela());
        assertEquals(YearMonth.of(2025, 8), r.primeiraFatura());
        assertEquals(LocalDate.of(2025, 8, 1), r.dataCompra());
    }

    @Test
    void mesmaCompraToleraCentavosDaDivisaoEDataProxima() {
        var r = RegraImportacao.reconstruir(new LinhaLida("2026-03-02", "X", 33.33, 2, 3, false), MAIO);
        // Cadastrada como 3x de 100,00 (33,34 + 33,33 + 33,33): total 100,00 x 99,99 reconstruído.
        assertTrue(RegraImportacao.mesmaCompra(r, 3, new BigDecimal("100.00"), LocalDate.of(2026, 3, 4)));
        assertFalse(RegraImportacao.mesmaCompra(r, 4, new BigDecimal("100.00"), LocalDate.of(2026, 3, 2)));
        assertFalse(RegraImportacao.mesmaCompra(r, 3, new BigDecimal("110.00"), LocalDate.of(2026, 3, 2)));
        assertFalse(RegraImportacao.mesmaCompra(r, 3, new BigDecimal("100.00"), LocalDate.of(2026, 3, 20)));
    }

    @Test
    void competenciaPeloVencimento() {
        assertEquals(MAIO, RegraImportacao.competenciaDoVencimento("2026-05-10"));
        assertNull(RegraImportacao.competenciaDoVencimento(""));
        assertNull(RegraImportacao.competenciaDoVencimento("10/05/2026"));
    }
}
