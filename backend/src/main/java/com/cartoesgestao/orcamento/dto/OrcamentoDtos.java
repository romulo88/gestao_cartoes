package com.cartoesgestao.orcamento.dto;

import com.cartoesgestao.compra.dto.Ref;
import com.cartoesgestao.conta.dto.ContaDtos.ContaResponse;
import com.cartoesgestao.movimento.dto.MovimentoDtos.MovimentoResponse;
import com.cartoesgestao.orcamento.RegraOrcamento.Situacao;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public final class OrcamentoDtos {

    private OrcamentoDtos() {
    }

    /** {@code valor} vazio = total da fatura; {@code contaId} vazio = conta sugerida do cartão. */
    public record PagarFaturaRequest(
            @NotNull LocalDate data,
            @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal valor,
            Integer contaId) {
    }

    public record PagamentoInfo(Integer id, BigDecimal valor, LocalDate data, Ref conta) {
    }

    /**
     * Fatura de um cartão no mês (do vencimento). {@code total} = soma das parcelas (muda
     * enquanto {@code aberta}); {@code contaSugerida} = conta de pagamento do cartão ou a padrão.
     */
    public record FaturaOrcamento(
            Ref cartao,
            YearMonth competencia,
            LocalDate dataFechamento,
            LocalDate dataVencimento,
            BigDecimal total,
            boolean aberta,
            Situacao situacao,
            PagamentoInfo pagamento,
            Ref contaSugerida) {
    }

    public record Resumo(int quantidade, BigDecimal total) {
    }

    /**
     * Tela do mês.
     *
     * @param saldoPrevistoFimMes saldo no último dia do mês se tudo o que está pendente (inclusive
     *     atrasado) for pago/recebido. Nulo sem contas.
     * @param atrasados despesas e faturas vencidas sem pagamento (de qualquer mês controlado).
     * @param proximos7Dias despesas e faturas pendentes que vencem de hoje a hoje + 7.
     * @param inicioDoControle menor data de saldo inicial: antes dela nada fica "atrasado".
     */
    public record OrcamentoResponse(
            YearMonth mes,
            LocalDate hoje,
            List<ContaResponse> contas,
            BigDecimal saldoHoje,
            BigDecimal saldoPrevistoFimMes,
            List<MovimentoResponse> receitas,
            List<MovimentoResponse> despesas,
            List<FaturaOrcamento> faturas,
            BigDecimal receitasPrevisto,
            BigDecimal receitasRealizado,
            BigDecimal despesasPrevisto,
            BigDecimal despesasRealizado,
            Resumo atrasados,
            Resumo proximos7Dias,
            LocalDate inicioDoControle) {
    }
}
