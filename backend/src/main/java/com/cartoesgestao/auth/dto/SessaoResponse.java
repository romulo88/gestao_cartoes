package com.cartoesgestao.auth.dto;

/**
 * @param token token de acesso (15 min de validade).
 * @param tokenAparelho só no login com "Manter conectado": token de aparelho de 30 dias que
 *     troca por um token de acesso novo. Não é devolvido de novo depois (não fica guardado).
 * @param aparelhoId aparelho desta sessão (com "Manter conectado"), para a tela marcar "este".
 */
public record SessaoResponse(String token, Integer usuarioId, String nome, String email, String tokenAparelho, Integer aparelhoId) {
}
