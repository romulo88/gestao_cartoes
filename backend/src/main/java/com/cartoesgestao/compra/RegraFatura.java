package com.cartoesgestao.compra;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Regras de fatura, sem dependência de Spring/JPA (dá para testar isolado).
 *
 * <p><b>Competência</b> = mês em que a fatura VENCE (como nos apps dos bancos; até a V3 era
 * o mês do fechamento - decisão do Romulo em 21/11/2026, junto com o orçamento: a fatura vira
 * despesa no mês em que o dinheiro sai). Uma compra feita antes do dia de fechamento cai na
 * fatura que fecha naquele mês; no dia do fechamento ou depois, na seguinte (o "melhor dia de
 * compra" é o próprio dia do fechamento). A fatura vence no mesmo mês do fechamento se o dia
 * de vencimento vier depois do de fechamento; senão, no mês seguinte.
 *
 * <p>Dia de fechamento/vencimento maior que o mês (ex.: 29, 30, 31 em fevereiro) vira o
 * último dia do mês.
 *
 * <p>Fechamento antecipado por fim de semana ou feriado NÃO é calculado aqui (decisão do
 * Romulo: tratar na mão). Para isso a compra aceita {@code primeiraFatura} informada,
 * que sobrepõe o cálculo.
 */
public final class RegraFatura {

    private RegraFatura() {
    }

    /** O vencimento cai no mês seguinte ao fechamento? */
    private static boolean venceNoMesSeguinte(int diaFechamento, int diaVencimento) {
        return diaVencimento <= diaFechamento;
    }

    /** Mês em que fecha a fatura da competência (mês do vencimento). */
    public static YearMonth mesDoFechamento(YearMonth competencia, int diaFechamento, int diaVencimento) {
        return venceNoMesSeguinte(diaFechamento, diaVencimento) ? competencia.minusMonths(1) : competencia;
    }

    /** Fatura (mês do vencimento) em que cai a 1ª parcela de uma compra feita em {@code dataCompra}. */
    public static YearMonth competenciaDaCompra(LocalDate dataCompra, int diaFechamento, int diaVencimento) {
        YearMonth mesDaCompra = YearMonth.from(dataCompra);
        LocalDate fechamentoNoMes = noDia(mesDaCompra, diaFechamento);
        YearMonth fecha = dataCompra.isBefore(fechamentoNoMes) ? mesDaCompra : mesDaCompra.plusMonths(1);
        return venceNoMesSeguinte(diaFechamento, diaVencimento) ? fecha.plusMonths(1) : fecha;
    }

    /** Dia em que a fatura da competência fecha. */
    public static LocalDate dataFechamento(YearMonth competencia, int diaFechamento, int diaVencimento) {
        return noDia(mesDoFechamento(competencia, diaFechamento, diaVencimento), diaFechamento);
    }

    /** Dia em que a fatura da competência vence (sempre no próprio mês da competência). */
    public static LocalDate dataVencimento(YearMonth competencia, int diaVencimento) {
        return noDia(competencia, diaVencimento);
    }

    /** Fatura que ainda está ABERTA hoje (recebe as compras de hoje). */
    public static YearMonth faturaAberta(LocalDate hoje, int diaFechamento, int diaVencimento) {
        return competenciaDaCompra(hoje, diaFechamento, diaVencimento);
    }

    /** Primeira fatura que ainda NÃO venceu: a anterior à aberta, se já fechou mas o
     * vencimento é hoje ou depois; senão, a própria aberta. Para o limite comprometido e
     * "faltam N parcelas", fatura vencida conta como paga - é daqui em diante que o dinheiro
     * ainda vai sair. */
    public static YearMonth primeiraNaoVencida(LocalDate hoje, int diaFechamento, int diaVencimento) {
        YearMonth aberta = faturaAberta(hoje, diaFechamento, diaVencimento);
        YearMonth anterior = aberta.minusMonths(1);
        return dataVencimento(anterior, diaVencimento).isBefore(hoje) ? aberta : anterior;
    }

    /** Divide o total em parcelas de centavos inteiros; a sobra dos centavos vai para a 1ª
     * (é como os emissores costumam fazer, e a soma bate sempre com o total). */
    public static List<BigDecimal> dividir(BigDecimal total, int qtdParcelas) {
        if (qtdParcelas < 1) {
            throw new IllegalArgumentException("qtdParcelas deve ser >= 1");
        }
        BigDecimal centavos = total.setScale(2, RoundingMode.HALF_UP).movePointRight(2);
        BigDecimal[] divisao = centavos.divideAndRemainder(BigDecimal.valueOf(qtdParcelas));
        BigDecimal base = divisao[0].movePointLeft(2).setScale(2);
        BigDecimal sobra = divisao[1].movePointLeft(2).setScale(2);
        List<BigDecimal> valores = new ArrayList<>(qtdParcelas);
        for (int i = 0; i < qtdParcelas; i++) {
            valores.add(i == 0 ? base.add(sobra) : base);
        }
        return valores;
    }

    private static LocalDate noDia(YearMonth mes, int dia) {
        return mes.atDay(Math.min(dia, mes.lengthOfMonth()));
    }
}
