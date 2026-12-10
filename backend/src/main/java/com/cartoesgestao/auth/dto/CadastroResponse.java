package com.cartoesgestao.auth.dto;

/** Cadastro não loga mais: a conta só entra depois de confirmar o e-mail (V12). */
public record CadastroResponse(String email) {
}
