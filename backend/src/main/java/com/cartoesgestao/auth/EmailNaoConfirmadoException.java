package com.cartoesgestao.auth;

import com.cartoesgestao.common.ForbiddenException;

/** Login com e-mail ainda não confirmado: 403 com {@code error = "Email Not Confirmed"}, para o
 * frontend oferecer "reenviar o link" (diferente de conta bloqueada, que também é 403). */
public class EmailNaoConfirmadoException extends ForbiddenException {

    public static final String CODIGO = "Email Not Confirmed";

    public EmailNaoConfirmadoException() {
        super("Confirme seu e-mail para entrar: abra o link que enviamos na sua caixa de entrada.");
    }
}
