package com.cartoesgestao.conta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.cartoesgestao.conta.dto.ContaDtos.ContaResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class InicioDoControleTest {

    private static final LocalDate CADASTRO = LocalDate.of(2026, 12, 1);
    private static final LocalDate BANCO = LocalDate.of(2026, 12, 10);

    private static ContaResponse conta(TipoConta tipo, LocalDate desde, String saldo) {
        return new ContaResponse(1, "x", tipo, null, BigDecimal.ZERO, desde, false, "#000000", true, new BigDecimal(saldo));
    }

    @Test
    void carteiraSemUsoNaoIniciaOControle() {
        ContaResponse carteira = conta(TipoConta.DINHEIRO, CADASTRO, "0.00");
        assertNull(ContaService.inicioDoControle(List.of(carteira)));
        assertEquals(BANCO, ContaService.inicioDoControle(List.of(carteira, conta(TipoConta.CORRENTE, BANCO, "0.00"))));
    }

    @Test
    void carteiraUsadaConta() {
        assertEquals(CADASTRO, ContaService.inicioDoControle(
                List.of(conta(TipoConta.DINHEIRO, CADASTRO, "50.00"), conta(TipoConta.CORRENTE, BANCO, "10.00"))));
    }
}
