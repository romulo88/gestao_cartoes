package com.cartoesgestao.usuario;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {

    @Query("select u from Usuario u where lower(u.email) = lower(:email)")
    Optional<Usuario> findByEmail(String email);

    /** Uma consulta pela chave a cada requisição autenticada (ver JwtAuthenticationFilter). */
    @Query("select new com.cartoesgestao.usuario.SituacaoAcesso(u.bloqueadoEm, u.acessoAte) from Usuario u where u.id = :id")
    Optional<SituacaoAcesso> situacao(Integer id);
}
