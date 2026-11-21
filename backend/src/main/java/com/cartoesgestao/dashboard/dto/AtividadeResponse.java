package com.cartoesgestao.dashboard.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Um item da lista "Últimos dias" do painel: compra no cartão, receita/despesa paga, fatura
 * paga ou transferência.
 *
 * @param valor sempre positivo; o {@code sentido} diz se entrou, saiu ou só mudou de conta.
 * @param cor cor do cartão (compra/fatura), da categoria (receita/despesa) ou da conta.
 */
public record AtividadeResponse(
        Tipo tipo, Integer id, LocalDate data, String descricao, String detalhe, BigDecimal valor, Sentido sentido, String cor) {

    public enum Tipo {
        COMPRA,
        RECEITA,
        DESPESA,
        FATURA,
        TRANSFERENCIA
    }

    public enum Sentido {
        ENTRADA,
        SAIDA,
        NEUTRO
    }
}
