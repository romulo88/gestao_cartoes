package com.cartoesgestao.common;

/** Serviço externo fora do ar ou não configurado (ex.: leitura de fatura sem chave da API) - 503. */
public class ServicoIndisponivelException extends RuntimeException {
    public ServicoIndisponivelException(String message) {
        super(message);
    }
}
