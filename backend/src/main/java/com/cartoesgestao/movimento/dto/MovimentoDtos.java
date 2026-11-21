package com.cartoesgestao.movimento.dto;

import com.cartoesgestao.compra.dto.Ref;
import com.cartoesgestao.movimento.Movimento;
import com.cartoesgestao.movimento.MovimentoRecorrente;
import com.cartoesgestao.movimento.TipoMovimento;
import com.cartoesgestao.orcamento.RegraOrcamento;
import com.cartoesgestao.orcamento.RegraOrcamento.Situacao;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

public final class MovimentoDtos {

    private MovimentoDtos() {
    }

    /**
     * POST e PUT. {@code contaId} vazio = conta padrão. Avulso: efetivado na data do
     * {@code vencimento} ({@code pagoEm} ignorado). Mês de conta fixa: {@code pagoEm} vale.
     */
    public record MovimentoRequest(
            @NotNull TipoMovimento tipo,
            @NotBlank @Size(max = 160) String descricao,
            Integer categoriaId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal valor,
            @NotNull LocalDate vencimento,
            Integer contaId,
            LocalDate pagoEm,
            @Size(max = 500) String observacao) {
    }

    /** "Paguei"/"Recebi". {@code valor} e {@code contaId} opcionais (mantêm os do movimento). */
    public record PagarRequest(
            @NotNull LocalDate data,
            @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal valor,
            Integer contaId) {
    }

    public record MovimentoResponse(
            Integer id,
            TipoMovimento tipo,
            String descricao,
            Ref categoria,
            BigDecimal valor,
            LocalDate vencimento,
            Ref conta,
            LocalDate pagoEm,
            Situacao situacao,
            Integer recorrenteId,
            String observacao) {

        public static MovimentoResponse de(Movimento m, LocalDate hoje, LocalDate inicioDoControle) {
            var cat = m.getCategoria();
            var conta = m.getConta();
            return new MovimentoResponse(
                    m.getId(),
                    m.getTipo(),
                    m.getDescricao(),
                    cat == null ? null : new Ref(cat.getId(), cat.getNome(), cat.getCor()),
                    m.getValor(),
                    m.getVencimento(),
                    conta == null ? null : new Ref(conta.getId(), conta.getNome(), conta.getCor()),
                    m.getPagoEm(),
                    RegraOrcamento.situacao(m.getVencimento(), m.getPagoEm() != null, hoje, inicioDoControle),
                    m.getRecorrenteId(),
                    m.getObservacao());
        }
    }

    /** POST e PUT de conta fixa. {@code inicio} vazio = mês atual. */
    public record RecorrenteRequest(
            @NotNull TipoMovimento tipo,
            @NotBlank @Size(max = 160) String descricao,
            Integer categoriaId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal valor,
            @NotNull @Min(1) @Max(31) Short diaVencimento,
            Integer contaId,
            YearMonth inicio,
            YearMonth fim,
            Boolean ativa) {
    }

    public record RecorrenteResponse(
            Integer id,
            TipoMovimento tipo,
            String descricao,
            Ref categoria,
            BigDecimal valor,
            int diaVencimento,
            Ref conta,
            YearMonth inicio,
            YearMonth fim,
            boolean ativa) {

        public static RecorrenteResponse de(MovimentoRecorrente r) {
            var cat = r.getCategoria();
            var conta = r.getConta();
            return new RecorrenteResponse(
                    r.getId(),
                    r.getTipo(),
                    r.getDescricao(),
                    cat == null ? null : new Ref(cat.getId(), cat.getNome(), cat.getCor()),
                    r.getValor(),
                    r.getDiaVencimento(),
                    conta == null ? null : new Ref(conta.getId(), conta.getNome(), conta.getCor()),
                    YearMonth.from(r.getInicio()),
                    r.getFim() == null ? null : YearMonth.from(r.getFim()),
                    r.getAtiva());
        }
    }
}
