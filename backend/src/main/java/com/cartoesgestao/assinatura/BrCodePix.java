package com.cartoesgestao.assinatura;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Locale;

/**
 * "Pix copia e cola" ESTÁTICO (BR Code, padrão EMV do Banco Central) com valor e identificador.
 * Não depende de banco nem de intermediário: qualquer app de banco lê. O identificador (txid,
 * campo 62-05) aparece no extrato/comprovante de quem recebe - é o código da conta (MF00012).
 *
 * <p>Campos: 00 formato · 26 conta Pix (GUI br.gov.bcb.pix + chave) · 52 categoria · 53 moeda
 * (986 = real) · 54 valor · 58 país · 59 nome (até 25) · 60 cidade (até 15) · 62 dados
 * adicionais (05 = txid) · 63 CRC16-CCITT de tudo, incluindo o "6304".
 */
public final class BrCodePix {

    private BrCodePix() {
    }

    public static String gerar(String chave, String nome, String cidade, BigDecimal valor, String txid) {
        String contaPix = campo("00", "br.gov.bcb.pix") + campo("01", chave);
        StringBuilder sb = new StringBuilder()
                .append(campo("00", "01"))
                .append(campo("26", contaPix))
                .append(campo("52", "0000"))
                .append(campo("53", "986"));
        if (valor != null) sb.append(campo("54", valor.setScale(2, RoundingMode.HALF_UP).toPlainString()));
        sb.append(campo("58", "BR"))
                .append(campo("59", limpar(nome, 25)))
                .append(campo("60", limpar(cidade, 15)))
                .append(campo("62", campo("05", txid == null || txid.isBlank() ? "***" : limparTxid(txid))))
                .append("6304");
        return sb + crc16(sb.toString());
    }

    private static String campo(String id, String valor) {
        return id + String.format("%02d", valor.length()) + valor;
    }

    /** Sem acento, maiúsculo, só caracteres seguros, cortado no limite do campo. */
    static String limpar(String s, int max) {
        String semAcento = Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String limpo = semAcento.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9 .-]", "").trim();
        return limpo.length() > max ? limpo.substring(0, max).trim() : limpo;
    }

    /** txid: só letras e números, até 25. */
    private static String limparTxid(String txid) {
        String s = txid.replaceAll("[^A-Za-z0-9]", "");
        return s.length() > 25 ? s.substring(0, 25) : s;
    }

    /** CRC16-CCITT-FALSE (polinômio 0x1021, início 0xFFFF), 4 dígitos hexadecimais maiúsculos. */
    static String crc16(String dados) {
        int crc = 0xFFFF;
        for (byte b : dados.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                crc = (crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1;
                crc &= 0xFFFF;
            }
        }
        return String.format("%04X", crc);
    }
}
