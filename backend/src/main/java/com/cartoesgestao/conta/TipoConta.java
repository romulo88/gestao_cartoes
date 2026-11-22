package com.cartoesgestao.conta;

public enum TipoConta {
    CORRENTE,
    POUPANCA,
    DINHEIRO,
    /** CDB, Tesouro, fundos... Aporte e resgate são transferências (não distorcem o orçamento). */
    INVESTIMENTO;

    /** Conta do dia a dia (corrente e dinheiro): é o que o orçamento e o painel chamam de
     * "contas correntes". Poupança e investimento ficam fora do saldo do orçamento. */
    public boolean diaADia() {
        return this == CORRENTE || this == DINHEIRO;
    }
}
