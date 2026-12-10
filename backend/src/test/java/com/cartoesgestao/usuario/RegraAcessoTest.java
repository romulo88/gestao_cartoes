package com.cartoesgestao.usuario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class RegraAcessoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 9);

    @Test
    void semPrazoNuncaVence() {
        assertFalse(RegraAcesso.vencido(null, HOJE));
        assertNull(RegraAcesso.diasRestantes(null, HOJE));
    }

    @Test
    void ultimoDiaAindaValeEDepoisVence() {
        assertFalse(RegraAcesso.vencido(HOJE, HOJE));
        assertTrue(RegraAcesso.vencido(HOJE.minusDays(1), HOJE));
        assertEquals(0L, RegraAcesso.diasRestantes(HOJE, HOJE));
    }

    @Test
    void testeGratisDe15DiasContandoHoje() {
        assertEquals(LocalDate.of(2026, 12, 23), RegraAcesso.fimDoTeste(HOJE));
    }

    @Test
    void maisUmAnoSomaDoFimAtualSeAindaVale() {
        assertEquals(LocalDate.of(2027, 12, 23), RegraAcesso.maisUmAno(LocalDate.of(2026, 12, 23), HOJE));
    }

    @Test
    void maisUmAnoContaDeHojeSeVencidoOuSemPrazo() {
        assertEquals(LocalDate.of(2027, 12, 9), RegraAcesso.maisUmAno(LocalDate.of(2026, 11, 1), HOJE));
        assertEquals(LocalDate.of(2027, 12, 9), RegraAcesso.maisUmAno(null, HOJE));
    }
}
