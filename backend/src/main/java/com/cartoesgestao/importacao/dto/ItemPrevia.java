package com.cartoesgestao.importacao.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Uma compra reconstruída a partir de uma linha da fatura, para a pessoa revisar antes de gravar.
 * A primeira fatura sai da competência escolhida na tela: competência - (parcelaAtual - 1) meses.
 *
 * @param aVencer ainda tem parcela depois da fatura importada (é o que pesa no futuro).
 * @param duplicada parece já estar cadastrada (mesmo cartão, parcelas, valor e data perto).
 * @param selecionada sugestão de marcar: a vencer e não duplicada.
 */
public record ItemPrevia(
        LocalDate dataCompra,
        String descricao,
        BigDecimal valorParcela,
        int parcelaAtual,
        int totalParcelas,
        BigDecimal valorTotal,
        Integer categoriaId,
        boolean aVencer,
        boolean duplicada,
        boolean selecionada) {
}
