package com.cartoesgestao.compra.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Várias compras de uma vez (importação de fatura). Grava tudo ou nada. */
public record CompraLoteRequest(@NotEmpty @Size(max = 300) List<@Valid CompraRequest> compras) {
}
