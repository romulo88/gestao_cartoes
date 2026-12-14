package com.cartoesgestao.importacao;

import com.cartoesgestao.common.InvalidRequestException;

/** PDF protegido sem senha ou com a senha errada: 400 com {@code error = "PDF Password"}, para a
 * tela mostrar o campo de senha. */
public class SenhaPdfException extends InvalidRequestException {

    public static final String CODIGO = "PDF Password";

    public SenhaPdfException(String mensagem) {
        super(mensagem);
    }
}
