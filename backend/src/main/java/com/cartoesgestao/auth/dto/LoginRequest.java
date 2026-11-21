package com.cartoesgestao.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** @param manterConectado opcional: true = este aparelho fica conectado por 30 dias. */
public record LoginRequest(@NotBlank String email, @NotBlank String senha, Boolean manterConectado) {
}
