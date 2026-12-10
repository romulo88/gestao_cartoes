package com.cartoesgestao.assinatura;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class BrCodePixTest {

    @Test
    void crcBateComOExemploDoManualDoBancoCentral() {
        String semCrc = "00020126580014br.gov.bcb.pix0136123e4567-e12b-12d1-a456-426655440000"
                + "5204000053039865802BR5913Fulano de Tal6008BRASILIA62070503***6304";
        assertEquals("1D3D", BrCodePix.crc16(semCrc));
    }

    @Test
    void montaOsCamposComValorNomeCidadeETxid() {
        String pix = BrCodePix.gerar("43267577000177", "Romtech Soluções", "Belo Horizonte", new BigDecimal("39.9"), "MF00012");
        assertTrue(pix.startsWith("000201"));
        assertTrue(pix.contains("26360014br.gov.bcb.pix011443267577000177"));
        assertTrue(pix.contains("540539.90"));
        assertTrue(pix.contains("5916ROMTECH SOLUCOES"));
        assertTrue(pix.contains("6014BELO HORIZONTE"));
        assertTrue(pix.contains("62110507MF00012"));
        // O CRC fecha o código e confere com o resto.
        assertEquals(BrCodePix.crc16(pix.substring(0, pix.length() - 4)), pix.substring(pix.length() - 4));
    }

    @Test
    void cortaNomeECidadeNoLimite() {
        assertEquals("ABCDEFGHIJKLMNO", BrCodePix.limpar("Abcdefghijklmnopqrs", 15));
        assertEquals("SAO JOAO DEL REI", BrCodePix.limpar("São João del-Rei!", 25).replace("-", " "));
    }
}
