package com.cartoesgestao.importacao;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import java.util.List;

/**
 * O que a IA devolve ao ler o PDF da fatura (structured output: o schema JSON sai deste record).
 * Campos sem valor vêm vazios/zero - o structured output não trabalha bem com nulos.
 */
public record FaturaLida(
        @JsonPropertyDescription("Data de vencimento desta fatura no formato AAAA-MM-DD; texto vazio se não aparecer")
        String vencimento,
        @JsonPropertyDescription("Todos os lançamentos cobrados nesta fatura, na ordem em que aparecem")
        List<LinhaLida> lancamentos) {
}
