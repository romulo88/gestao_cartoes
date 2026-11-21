package com.cartoesgestao.auth;

/** Nome legível do aparelho a partir do User-Agent ("Chrome no Android"). Sem Spring: testável. */
public final class RegraAparelho {

    private RegraAparelho() {
    }

    public static String descrever(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return "Aparelho desconhecido";
        String ua = userAgent;
        // Ordem importa: Edge e Opera também dizem "Chrome"; Chrome também diz "Safari".
        String navegador = ua.contains("Edg/") ? "Edge"
                : ua.contains("OPR/") ? "Opera"
                : ua.contains("SamsungBrowser") ? "Samsung Internet"
                : ua.contains("Firefox/") || ua.contains("FxiOS") ? "Firefox"
                : ua.contains("Chrome/") || ua.contains("CriOS") ? "Chrome"
                : ua.contains("Safari/") ? "Safari"
                : "Navegador";
        String sistema = ua.contains("iPhone") ? "iPhone"
                : ua.contains("iPad") ? "iPad"
                : ua.contains("Android") ? "Android"
                : ua.contains("Windows") ? "Windows"
                : ua.contains("Mac OS X") || ua.contains("Macintosh") ? "Mac"
                : ua.contains("Linux") ? "Linux"
                : null;
        return sistema == null ? navegador : navegador + " no " + sistema;
    }
}
