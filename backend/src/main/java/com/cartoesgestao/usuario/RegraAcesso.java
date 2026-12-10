package com.cartoesgestao.usuario;

import java.time.LocalDate;

/** Prazo de acesso (plano anual). {@code acessoAte} é o último dia com acesso, inclusive;
 * null = sem prazo. */
public final class RegraAcesso {

    /** Teste grátis de toda conta nova. */
    public static final int DIAS_GRATIS = 15;

    private RegraAcesso() {
    }

    public static boolean vencido(LocalDate acessoAte, LocalDate hoje) {
        return acessoAte != null && hoje.isAfter(acessoAte);
    }

    /** Conta nova: 15 dias contando hoje (cadastro em 09/12 → acesso até 23/12). */
    public static LocalDate fimDoTeste(LocalDate hoje) {
        return hoje.plusDays(DIAS_GRATIS - 1L);
    }

    /** "+1 ano": soma a partir do fim atual se ainda vale (quem renova antes não perde dias),
     * senão a partir de hoje. Sem prazo também conta de hoje. */
    public static LocalDate maisUmAno(LocalDate acessoAte, LocalDate hoje) {
        LocalDate base = acessoAte != null && !acessoAte.isBefore(hoje) ? acessoAte : hoje;
        return base.plusYears(1);
    }

    /** Dias que faltam (0 = vence hoje; negativo = vencido); null sem prazo. */
    public static Long diasRestantes(LocalDate acessoAte, LocalDate hoje) {
        return acessoAte == null ? null : java.time.temporal.ChronoUnit.DAYS.between(hoje, acessoAte);
    }
}
