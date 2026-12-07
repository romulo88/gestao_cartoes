package com.cartoesgestao.cartao.dto;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * Parcelas já lançadas nas próximas faturas de um cartão (tela Cartões).
 *
 * @param desde primeira fatura ainda não vencida do cartão (mesma regra do limite comprometido).
 * @param comprometido soma de todas as parcelas de {@code desde} em diante (inclusive além do gráfico).
 * @param comprometidoFixo parte do {@code comprometido} que é despesa fixa (seguro, assinatura).
 * @param faturas quantas faturas de {@code desde} em diante têm parcela.
 * @param meses até 12 meses a partir de {@code desde}, cortado depois do último com valor.
 */
public record ProximasFaturas(
        Integer cartaoId,
        YearMonth desde,
        BigDecimal comprometido,
        BigDecimal comprometidoFixo,
        int faturas,
        List<Mes> meses) {

    /**
     * @param fixo parte do {@code total} que é despesa fixa.
     * @param previsto cobranças de recorrências que ainda não viraram compra (fora do total).
     */
    public record Mes(YearMonth competencia, BigDecimal total, BigDecimal fixo, BigDecimal previsto) {
    }
}
