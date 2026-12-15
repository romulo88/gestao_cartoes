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
     * Despesa fixa paga no cartão (seguro, assinatura) que cai na fatura do mês. Só para ver:
     * o valor já está no total da fatura e não entra de novo nas despesas nem no saldo.
     *
     * @param compraId nulo quando {@code previsto} (cobrança de recorrência que ainda não virou compra).
     */
    public record FixaCartao(
            Integer compraId,
            Integer recorrenciaId,
            String descricao,
            Ref cartao,
            int numero,
            int qtdParcelas,
            BigDecimal valor,
            boolean previsto) {
    }

    /**
     * Tela do mês.
     *
     * @param saldoPrevistoFimMes saldo no último dia do mês se tudo o que está pendente (inclusive
     *     atrasado) for pago/recebido. Nulo sem contas.
     * @param atrasados despesas e faturas vencidas sem pagamento (de qualquer mês controlado).
     * @param proximos7Dias despesas e faturas pendentes que vencem de hoje a hoje + 7.
     * @param inicioDoControle menor data de saldo inicial: antes dela nada fica "atrasado".
     * @param fixasCartao despesas fixas nas faturas do mês (informativo, ver {@link FixaCartao}).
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
            LocalDate inicioDoControle,
            List<FixaCartao> fixasCartao,
            BigDecimal fixasCartaoTotal) {
    }

    /** Fatura do mês seguinte no painel: só o que o card "Já devo em" usa. */
    public record FaturaPainel(Ref cartao, BigDecimal total, boolean aberta, PagamentoInfo pagamento) {
    }

    /** Mês seguinte no painel: despesas (fixas e agendadas), faturas e receitas previstas. */
    public record ProximoMesPainel(
            YearMonth mes,
            List<MovimentoResponse> despesas,
            List<FaturaPainel> faturas,
            BigDecimal receitasPrevisto) {
    }

    /**
     * Resumo leve para os cards do painel (despesas mensais e "Já devo em"), no lugar de dois
     * Orçamentos inteiros (eram ~34 SQL; este faz ~6 além da geração das contas fixas).
     *
     * @param despesasFixasAtual despesas de contas fixas do mês de hoje (com a situação).
     */
    public record PainelOrcamento(
            YearMonth mesAtual,
            List<MovimentoResponse> despesasFixasAtual,
            ProximoMesPainel proximo,
            ResumoMesPainel resumo) {
    }

    /**
     * Destaque do painel ("Como está dezembro"), sempre do mês de hoje. Mesma conta do saldo
     * previsto do Orçamento: {@code saldoPrevisto} = saldo das contas do dia a dia no fim do mês
     * + {@code entra} - {@code saiDespesas} - {@code saiFaturas} (pendentes até o fim do mês,
     * atrasados inclusive). {@code contasDoMes}/{@code contasPagas}: despesas fixas + faturas do
     * mês (o "Despesas + faturas" do Orçamento). Nulo sem contas cadastradas.
     */
    public record ResumoMesPainel(
            BigDecimal saldoHoje,
            BigDecimal entra,
            BigDecimal saiDespesas,
            BigDecimal saiFaturas,
            BigDecimal saldoPrevisto,
            BigDecimal contasDoMes,
            BigDecimal contasPagas) {
    }
}
