package com.cartoesgestao.importacao;

import static org.junit.jupiter.api.Assertions.*;

import com.cartoesgestao.common.InvalidRequestException;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.junit.jupiter.api.Test;

class AberturaPdfTest {

    private static byte[] pdf(String senhaUsuario, String senhaDono) throws Exception {
        try (PDDocument doc = new PDDocument()) {
            doc.addPage(new PDPage());
            if (senhaUsuario != null) {
                StandardProtectionPolicy p = new StandardProtectionPolicy(senhaDono, senhaUsuario, new AccessPermission());
                p.setEncryptionKeyLength(256);
                doc.protect(p);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }

    @Test
    void semProtecaoVoltaIgual() throws Exception {
        byte[] original = pdf(null, null);
        assertSame(original, AberturaPdf.semSenha(original, null));
    }

    @Test
    void comSenhaPedeASenhaEDepoisAbre() throws Exception {
        byte[] protegido = pdf("12345", "dono");
        SenhaPdfException semSenha = assertThrows(SenhaPdfException.class, () -> AberturaPdf.semSenha(protegido, null));
        assertTrue(semSenha.getMessage().contains("tem senha"));
        SenhaPdfException errada = assertThrows(SenhaPdfException.class, () -> AberturaPdf.semSenha(protegido, "99999"));
        assertTrue(errada.getMessage().contains("incorreta"));

        byte[] aberto = AberturaPdf.semSenha(protegido, "12345");
        try (PDDocument doc = Loader.loadPDF(aberto)) { // abre sem senha nenhuma
            assertFalse(doc.isEncrypted());
            assertEquals(1, doc.getNumberOfPages());
        }
    }

    @Test
    void soRestricaoDeCopiaAbreSemPedirSenha() throws Exception {
        byte[] aberto = AberturaPdf.semSenha(pdf("", "dono"), null);
        try (PDDocument doc = Loader.loadPDF(aberto)) {
            assertFalse(doc.isEncrypted());
        }
    }

    @Test
    void arquivoQuebradoNaoPedeSenha() {
        byte[] lixo = "%PDF-1.4 isto nao e um pdf".getBytes(StandardCharsets.US_ASCII);
        InvalidRequestException e = assertThrows(InvalidRequestException.class, () -> AberturaPdf.semSenha(lixo, null));
        assertFalse(e instanceof SenhaPdfException);
    }
}
