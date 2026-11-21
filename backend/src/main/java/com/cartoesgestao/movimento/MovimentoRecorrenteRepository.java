package com.cartoesgestao.movimento;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MovimentoRecorrenteRepository extends JpaRepository<MovimentoRecorrente, Integer> {

    @EntityGraph(attributePaths = {"categoria", "conta"})
    List<MovimentoRecorrente> findByUsuarioIdOrderByAtivaDescTipoAscDescricaoAsc(Integer usuarioId);

    @EntityGraph(attributePaths = {"categoria", "conta"})
    Optional<MovimentoRecorrente> findByIdAndUsuarioId(Integer id, Integer usuarioId);

    /** Ativas que ainda não geraram até {@code ate} (de todos os usuários - agendador). */
    @Query("select r.id from MovimentoRecorrente r where r.ativa = true and (r.geradoAte is null or r.geradoAte < :ate)")
    List<Integer> idsParaGerar(@Param("ate") LocalDate ate);

    /** Idem, só de um usuário (a tela do mês garante que o mês atual e o seguinte existem). */
    @Query("""
            select r.id from MovimentoRecorrente r
             where r.usuarioId = :usuarioId and r.ativa = true and (r.geradoAte is null or r.geradoAte < :ate)
            """)
    List<Integer> idsParaGerarDoUsuario(@Param("usuarioId") Integer usuarioId, @Param("ate") LocalDate ate);

    /** Trava a linha durante a geração: agendador e requisição não geram o mesmo mês. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from MovimentoRecorrente r where r.id = :id")
    Optional<MovimentoRecorrente> travar(@Param("id") Integer id);
}
