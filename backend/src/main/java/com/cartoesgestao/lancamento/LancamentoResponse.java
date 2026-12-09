package com.cartoesgestao.lancamento;

import com.cartoesgestao.compra.dto.CompraResponse;
import com.cartoesgestao.compra.dto.Ref;
import com.cartoesgestao.movimento.dto.MovimentoDtos.MovimentoResponse;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Uma linha da lista de Lançamentos: compra no cartão, despesa no débito/Pix ou transferência.
 * Só o campo do tipo vem preenchido.
 */
public record LancamentoResponse(
        TipoLancamento tipo,
        LocalDate data,
        CompraResponse compra,
        MovimentoResponse movimento,
        TransferenciaItem transferencia) {

    public enum TipoLancamento {
        CARTAO, DEBITO, TRANSFERENCIA
    }

    public record TransferenciaItem(Integer id, String descricao, BigDecimal valor, LocalDate data, Ref origem, Ref destino) {
    }
}
