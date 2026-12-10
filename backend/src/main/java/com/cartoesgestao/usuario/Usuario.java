package com.cartoesgestao.usuario;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "usuarios")
@Getter
@Setter
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_usuario")
    private Integer id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 160)
    private String email;

    @Column(name = "senha_hash", nullable = false, length = 100)
    private String senhaHash;

    @Column(name = "ultimo_login")
    private LocalDateTime ultimoLogin;

    /** Dono do sistema: menu Administração e /api/admin/** (ligado à mão no banco). */
    @Column(nullable = false)
    private boolean admin;

    /** Preenchido = conta bloqueada pelo admin (não entra; nada é apagado). */
    @Column(name = "bloqueado_em")
    private LocalDateTime bloqueadoEm;

    /** Último dia com acesso, inclusive. null = sem prazo. */
    @Column(name = "acesso_ate")
    private LocalDate acessoAte;

    /** Quando abriu o link do e-mail do cadastro. null = ainda não confirmou (não entra). */
    @Column(name = "email_confirmado_em")
    private LocalDateTime emailConfirmadoEm;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public boolean isEmailConfirmado() {
        return emailConfirmadoEm != null;
    }

    public boolean isBloqueado() {
        return bloqueadoEm != null;
    }

    /** Venceu: passou do último dia com acesso. */
    public boolean acessoVencido(LocalDate hoje) {
        return RegraAcesso.vencido(acessoAte, hoje);
    }
}
