package com.cartoesgestao.importacao;

import com.cartoesgestao.common.InvalidRequestException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;

/**
 * Fatura com senha (muitos bancos protegem com parte do CPF): abre com a senha digitada e devolve
 * uma cópia SEM proteção, só em memória, para a IA ler. A senha não é guardada nem registrada em log.
 */
final class AberturaPdf {

    private AberturaPdf() {}

    static byte[] semSenha(byte[] pdf, String senha) {
        boolean semSenhaDigitada = senha == null || senha.isEmpty();
        try (PDDocument doc = Loader.loadPDF(pdf, semSenhaDigitada ? "" : senha)) {
            if (!doc.isEncrypted()) return pdf;
            // Abriu (senha certa ou só restrição de impressão/cópia): tira a proteção da cópia.
            doc.setAllSecurityToBeRemoved(true);
            ByteArrayOutputStream saida = new ByteArrayOutputStream(pdf.length);
            doc.save(saida);
            return saida.toByteArray();
        } catch (InvalidPasswordException e) {
            throw new SenhaPdfException(semSenhaDigitada
                    ? "Esse PDF tem senha. Digite a senha para o sistema abrir a fatura."
                    : "Senha do PDF incorreta. Confira e tente de novo.");
        } catch (IOException e) {
            throw new InvalidRequestException("Não deu para abrir o PDF. Confira se o arquivo não está corrompido.");
        }
    }
}
