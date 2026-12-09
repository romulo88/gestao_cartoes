package com.cartoesgestao.auth;

import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RedefinicaoSenhaRepository extends JpaRepository<RedefinicaoSenha, Integer> {

    Optional<RedefinicaoSenha> findByTokenHash(String tokenHash);

    long countByUsuarioIdAndCreatedAtAfter(Integer usuarioId, LocalDateTime desde);

    /** Depois de redefinir: os outros links pendentes do usuário deixam de valer. */
    @Modifying(flushAutomatically = true)
    @Query("delete from RedefinicaoSenha r where r.usuarioId = :usuarioId and r.usadoEm is null")
    int apagarPendentes(@Param("usuarioId") Integer usuarioId);

    /** Faxina: pedidos antigos (usados ou vencidos). */
    @Modifying
    @Query("delete from RedefinicaoSenha r where r.createdAt < :antesDe")
    int apagarAntigos(@Param("antesDe") LocalDateTime antesDe);
}
