package com.cartoesgestao.auth;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

/** Aparelho com "Manter conectado": guarda só o hash do token de aparelho. */
@Entity
@Table(name = "aparelhos_conectados")
@Getter
@Setter
public class AparelhoConectado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_aparelho")
    private Integer id;

    @Column(name = "usuario_id", nullable = false)
    private Integer usuarioId;

    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Column(nullable = false, length = 160)
    private String descricao;

    @Column(name = "ultimo_uso", nullable = false)
    private LocalDateTime ultimoUso;

    @Column(name = "expira_em", nullable = false)
    private LocalDateTime expiraEm;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
