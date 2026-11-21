package com.cartoesgestao.orcamento;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** Regras do orçamento sem Spring/JPA (testáveis isoladas). */
public final class RegraOrcamento {

    private RegraOrcamento() {
    }

    /**
     * PAGO; PENDENTE (vence hoje ou depois); ATRASADO (venceu e não foi pago); ANTERIOR (venceu
     * antes de o orçamento começar a ser controlado - antes do saldo inicial mais antigo, ou
     * sem nenhuma conta - e por isso não conta como atraso).
     */
    public enum Situacao {
        PAGO,
        PENDENTE,
        ATRASADO,
        ANTERIOR
    }

    public static Situacao situacao(LocalDate vencimento, boolean pago, LocalDate hoje, LocalDate inicioDoControle) {
        if (pago) return Situacao.PAGO;
        if (!vencimento.isBefore(hoje)) return Situacao.PENDENTE;
        return inicioDoControle != null && !vencimento.isBefore(inicioDoControle) ? Situacao.ATRASADO : Situacao.ANTERIOR;
    }

    /**
     * Meses que uma conta fixa ainda precisa gerar, até {@code ate} (inclusive). Cada mês é
     * gerado uma vez só ({@code geradoAte}); a primeira geração começa no mês atual (não
     * cria atrasados retroativos), ou no {@code inicio} se for depois.
     */
    public static List<YearMonth> mesesAGerar(
            YearMonth inicio, YearMonth fim, YearMonth geradoAte, YearMonth mesAtual, YearMonth ate) {
        YearMonth de = geradoAte == null ? max(inicio, mesAtual) : max(inicio, geradoAte.plusMonths(1));
        YearMonth limite = fim != null && fim.isBefore(ate) ? fim : ate;
        List<YearMonth> meses = new ArrayList<>();
        for (YearMonth m = de; !m.isAfter(limite); m = m.plusMonths(1)) meses.add(m);
        return meses;
    }

    /** Vencimento da conta fixa no mês (dia 31 em fevereiro vira 28/29). */
    public static LocalDate vencimentoNoMes(YearMonth mes, int dia) {
        return mes.atDay(Math.min(dia, mes.lengthOfMonth()));
    }

    private static YearMonth max(YearMonth a, YearMonth b) {
        return a.isAfter(b) ? a : b;
    }
}
