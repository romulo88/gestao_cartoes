package com.cartoesgestao.auth;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AparelhoConectadoRepository extends JpaRepository<AparelhoConectado, Integer> {

    Optional<AparelhoConectado> findByTokenHash(String tokenHash);

    Optional<AparelhoConectado> findByIdAndUsuarioId(Integer id, Integer usuarioId);

    List<AparelhoConectado> findByUsuarioIdOrderByUltimoUsoDesc(Integer usuarioId);

    @Modifying
    @Query("delete from AparelhoConectado a where a.usuarioId = :usuarioId")
    int apagarDoUsuario(@Param("usuarioId") Integer usuarioId);

    @Modifying
    @Query("delete from AparelhoConectado a where a.expiraEm < :agora")
    int apagarVencidos(@Param("agora") LocalDateTime agora);
}
