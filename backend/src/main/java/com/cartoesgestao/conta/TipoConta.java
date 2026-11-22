package com.cartoesgestao.conta;

public enum TipoConta {
    CORRENTE,
    POUPANCA,
    DINHEIRO,
    /** CDB, Tesouro, fundos... Aporte e resgate são transferências (não distorcem o orçamento). */
    INVESTIMENTO
}
