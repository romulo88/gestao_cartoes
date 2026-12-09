package com.cartoesgestao.dashboard.dto;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Um mês do gráfico "Receitas x Despesas" do painel (pela data em que o dinheiro entra/sai das
 * contas do dia a dia). {@code realizado} = já aconteceu até hoje; {@code previsto} = ainda vai
 * acontecer no mês (pendentes, agendados, faturas sem pagamento, contas fixas ainda não geradas).
 */
public record ReceitasDespesasMes(
        YearMonth mes,
        Valor receitas,
        /** Contas fixas (aluguel, escola...). */
        Valor fixas,
        /** Faturas de cartão: pagas pela data do pagamento; em aberto pelo mês do vencimento. */
        Valor faturas,
        /** Débito/Pix: despesas avulsas. */
        Valor debito,
        /** Transferências das correntes para poupança/investimento, menos os resgates. Não é gasto. */
        Valor guardado) {

    public record Valor(BigDecimal realizado, BigDecimal previsto) {
    }
}
