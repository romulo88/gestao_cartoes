package com.cartoesgestao.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TokenLinkTest {

    @Test
    void tokenTem43CaracteresUrlSafeEEhUnico() {
        String a = TokenLink.gerar();
        String b = TokenLink.gerar();
        assertEquals(43, a.length());
        assertTrue(TokenLink.formatoValido(a));
        assertNotEquals(a, b);
    }

    @Test
    void hashEhDeterministicoEHex64() {
        String h = TokenLink.hash("abc");
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", h);
        assertEquals(h, TokenLink.hash("abc"));
    }

    @Test
    void formatoInvalidoNaoVaiAoBanco() {
        assertFalse(TokenLink.formatoValido(null));
        assertFalse(TokenLink.formatoValido(""));
        assertFalse(TokenLink.formatoValido("curto"));
        assertFalse(TokenLink.formatoValido("a".repeat(42) + "/"));
        assertFalse(TokenLink.formatoValido("' or 1=1 --" + "a".repeat(32)));
    }
}
