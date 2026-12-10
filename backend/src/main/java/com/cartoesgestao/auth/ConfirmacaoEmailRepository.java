package com.cartoesgestao.auth;

import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConfirmacaoEmailRepository extends JpaRepository<ConfirmacaoEmail, Integer> {

    Optional<ConfirmacaoEmail> findByTokenHash(String tokenHash);

    long countByUsuarioIdAndCreatedAtAfter(Integer usuarioId, LocalDateTime desde);

    /** Depois de confirmar: os outros links pendentes do usuário deixam de valer. */
    @Modifying(flushAutomatically = true)
    @Query("delete from ConfirmacaoEmail c where c.usuarioId = :usuarioId and c.usadoEm is null")
    int apagarPendentes(@Param("usuarioId") Integer usuarioId);

    /** Faxina: links antigos (usados ou vencidos). */
    @Modifying
    @Query("delete from ConfirmacaoEmail c where c.createdAt < :antesDe")
    int apagarAntigos(@Param("antesDe") LocalDateTime antesDe);
}
