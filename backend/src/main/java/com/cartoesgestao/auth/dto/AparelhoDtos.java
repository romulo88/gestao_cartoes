package com.cartoesgestao.auth.dto;

import com.cartoesgestao.auth.AparelhoConectado;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

public final class AparelhoDtos {

    private AparelhoDtos() {
    }

    /** Corpo de /api/auth/aparelho/renovar e /sair. */
    public record TokenAparelhoRequest(@NotBlank String token) {
    }

    public record AparelhoResponse(Integer id, String descricao, LocalDateTime conectadoEm, LocalDateTime ultimoUso, LocalDateTime expiraEm) {

        public static AparelhoResponse de(AparelhoConectado a) {
            return new AparelhoResponse(a.getId(), a.getDescricao(), a.getCreatedAt(), a.getUltimoUso(), a.getExpiraEm());
        }
    }
}
