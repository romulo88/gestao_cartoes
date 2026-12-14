package com.cartoesgestao.importacao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/** Regras puras da importação de fatura (testadas em RegraImportacaoTest). */
public final class RegraImportacao {

    /** Máximo de parcelas aceito pelo cadastro de compra. */
    static final int MAX_PARCELAS = 72;

    private RegraImportacao() {
    }

    /** Compra reconstruída: "03/10 de R$ 100" vira 10x de R$ 100 (R$ 1.000), 1ª fatura 2 meses antes. */
    public record Reconstruida(
            LocalDate dataCompra, int parcelaAtual, int totalParcelas, BigDecimal valorParcela, BigDecimal valorTotal,
            YearMonth primeiraFatura, boolean aVencer) {
    }

    public static Reconstruida reconstruir(LinhaLida linha, YearMonth competencia) {
        int total = Math.min(Math.max(linha.totalParcelas(), 1), MAX_PARCELAS);
        int atual = Math.min(Math.max(linha.parcelaAtual(), 1), total);
        BigDecimal parcela = BigDecimal.valueOf(Math.abs(linha.valor())).setScale(2, RoundingMode.HALF_UP);
        YearMonth primeira = competencia.minusMonths(atual - 1L);
        LocalDate data = lerData(linha.data());
        if (data == null) data = primeira.atDay(1);
        return new Reconstruida(data, atual, total, parcela, parcela.multiply(BigDecimal.valueOf(total)),
                primeira, atual < total);
    }

    /**
     * Parece a mesma compra já cadastrada: mesmas parcelas, total igual (tolerância de 1 centavo por
     * parcela - a sobra da divisão vai para a 1ª parcela) e data da compra até 5 dias de diferença.
     */
    public static boolean mesmaCompra(Reconstruida r, int qtdParcelas, BigDecimal valorTotal, LocalDate dataCompra) {
        if (qtdParcelas != r.totalParcelas()) return false;
        BigDecimal tolerancia = BigDecimal.valueOf(qtdParcelas + 1L).movePointLeft(2);
        if (valorTotal.subtract(r.valorTotal()).abs().compareTo(tolerancia) > 0) return false;
        return Math.abs(ChronoUnit.DAYS.between(dataCompra, r.dataCompra())) <= 5;
    }

    /** "2026-05-10" → mês 2026-05; vazio ou inválido → null. */
    public static YearMonth competenciaDoVencimento(String vencimento) {
        LocalDate d = lerData(vencimento);
        return d == null ? null : YearMonth.from(d);
    }

    static LocalDate lerData(String texto) {
        if (texto == null || texto.isBlank()) return null;
        try {
            return LocalDate.parse(texto.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
