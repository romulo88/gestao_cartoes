package com.cartoesgestao.importacao.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * @param competencia fatura lida ("2026-05", pelo mês do vencimento, como no resto do sistema).
 * @param competenciaDetectada false = a IA não achou o vencimento e foi usada a última fatura
 *     fechada do cartão; a tela pede para conferir.
 * @param creditosIgnorados pagamentos/estornos da fatura, que não viram compra.
 */
public record PreviaImportacao(
        String competencia,
        boolean competenciaDetectada,
        LocalDate vencimento,
        List<ItemPrevia> itens,
        int creditosIgnorados) {
}
