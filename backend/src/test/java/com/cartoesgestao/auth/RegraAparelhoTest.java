package com.cartoesgestao.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RegraAparelhoTest {

    @Test
    void descreveOsCasosComuns() {
        assertEquals("Chrome no Android", RegraAparelho.descrever(
                "Mozilla/5.0 (Linux; Android 14; SM-S918B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Mobile Safari/537.36"));
        assertEquals("Safari no iPhone", RegraAparelho.descrever(
                "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1"));
        assertEquals("Edge no Windows", RegraAparelho.descrever(
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36 Edg/130.0"));
        assertEquals("Chrome no Windows", RegraAparelho.descrever(
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36"));
        assertEquals("Firefox no Mac", RegraAparelho.descrever(
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 14.5; rv:132.0) Gecko/20100101 Firefox/132.0"));
        assertEquals("Aparelho desconhecido", RegraAparelho.descrever(null));
        assertEquals("Navegador", RegraAparelho.descrever("curl/8.4.0"));
    }
}
