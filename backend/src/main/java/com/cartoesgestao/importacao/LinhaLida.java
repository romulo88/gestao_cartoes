package com.cartoesgestao.importacao;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/** Uma linha de lançamento da fatura, como a IA leu. */
public record LinhaLida(
        @JsonPropertyDescription("Data da compra no formato AAAA-MM-DD (se a linha não tiver ano, deduza pelo período da fatura)")
        String data,
        @JsonPropertyDescription("Descrição do estabelecimento como aparece, sem a indicação de parcela")
        String descricao,
        @JsonPropertyDescription("Valor cobrado NESTA fatura (o da parcela, se parcelada), em reais, sempre positivo")
        double valor,
        @JsonPropertyDescription("Número da parcela cobrada nesta fatura (o 3 de '03/10'); 0 se for à vista")
        int parcelaAtual,
        @JsonPropertyDescription("Total de parcelas da compra (o 10 de '03/10'); 0 se for à vista")
        int totalParcelas,
        @JsonPropertyDescription("true para pagamento da fatura, estorno, crédito ou ajuste a favor do cliente")
        boolean credito) {
}
