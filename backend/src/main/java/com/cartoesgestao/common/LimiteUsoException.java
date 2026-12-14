package com.cartoesgestao.common;

/** Passou do limite de uso de algo que custa (ex.: importações de fatura por dia) - 429. */
public class LimiteUsoException extends RuntimeException {
    public LimiteUsoException(String message) {
        super(message);
    }
}
