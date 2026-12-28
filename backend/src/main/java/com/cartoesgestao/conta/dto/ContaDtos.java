package com.cartoesgestao.conta.dto;

import com.cartoesgestao.conta.Conta;
import com.cartoesgestao.conta.TipoConta;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public final class ContaDtos {

    private ContaDtos() {
    }

    /** POST e PUT (o PUT substitui tudo). {@code padrao}/{@code ativa} opcionais. */
    public record ContaRequest(
            @NotBlank @Size(max = 60) String nome,
            @NotNull TipoConta tipo,
            @Size(max = 60) String titular,
            @NotNull @Digits(integer = 10, fraction = 2) BigDecimal saldoInicial,
            @NotNull LocalDate dataSaldoInicial,
            Boolean padrao,
            @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "deve ser uma cor no formato #RRGGBB") String cor,
            Boolean ativa) {
    }

    /** @param saldo saldo hoje (calculado). */
    public record ContaResponse(
            Integer id,
            String nome,
            TipoConta tipo,
            String titular,
            BigDecimal saldoInicial,
            LocalDate dataSaldoInicial,
            boolean padrao,
            String cor,
            boolean ativa,
            BigDecimal saldo) {

        public static ContaResponse de(Conta c, BigDecimal saldo) {
            return new ContaResponse(c.getId(), c.getNome(), c.getTipo(), c.getTitular(), c.getSaldoInicial(),
                    c.getDataSaldoInicial(), c.getPadrao(), c.getCor(), c.getAtiva(), saldo);
        }

        /** Carteira que ninguém usou ainda (toda conta nova nasce com uma, zerada). */
        public boolean carteiraSemUso() {
            return tipo == TipoConta.DINHEIRO && saldoInicial.signum() == 0 && saldo.signum() == 0;
        }
    }

    public record TransferenciaRequest(
            @NotNull Integer contaOrigemId,
            @NotNull Integer contaDestinoId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal valor,
            @NotNull LocalDate data,
            @Size(max = 160) String descricao) {
    }

    /** "O banco diz X" no fim do dia {@code data}. */
    public record AjusteRequest(
            @NotNull @Digits(integer = 10, fraction = 2) BigDecimal saldoInformado,
            @NotNull LocalDate data) {
    }

    public enum TipoLinha {
        SALDO_INICIAL,
        RECEITA,
        DESPESA,
        FATURA,
        TRANSFERENCIA_ENTRADA,
        TRANSFERENCIA_SAIDA,
        AJUSTE
    }

    /**
     * Uma linha do extrato. {@code valor} já com sinal (saída negativa); {@code saldo} = saldo
     * da conta depois dela. {@code id} é o do registro de origem (movimento, transferência...),
     * para a tela poder abrir/desfazer.
     */
    public record LinhaExtrato(
            TipoLinha tipo, Integer id, LocalDate data, String descricao, String detalhe, BigDecimal valor, BigDecimal saldo) {
    }

    public record ExtratoResponse(
            ContaResponse conta, YearMonth mes, BigDecimal saldoAnterior, List<LinhaExtrato> linhas, BigDecimal saldoFinal) {
    }
}
