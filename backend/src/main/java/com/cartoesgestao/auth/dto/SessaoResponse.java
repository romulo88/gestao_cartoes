package com.cartoesgestao.auth.dto;

import java.time.LocalDate;

/**
 * @param token token de acesso (15 min de validade).
 * @param tokenAparelho só no login com "Manter conectado": token de aparelho de 30 dias que
 *     troca por um token de acesso novo. Não é devolvido de novo depois (não fica guardado).
 * @param aparelhoId aparelho desta sessão (com "Manter conectado"), para a tela marcar "este".
 * @param admin mostra o menu Administração (a API confere de novo no banco).
 * @param acessoAte último dia com acesso; null = sem prazo.
 * @param acessoVencido passou do prazo: o frontend abre a tela de renovação (a API responde
 *     402 fora de /api/auth e /api/assinatura).
 */
public record SessaoResponse(
        String token,
        Integer usuarioId,
        String nome,
        String email,
        String tokenAparelho,
        Integer aparelhoId,
        boolean admin,
        LocalDate acessoAte,
        boolean acessoVencido) {
}
