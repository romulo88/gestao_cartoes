package com.cartoesgestao.conta;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransferenciaRepository extends JpaRepository<Transferencia, Integer> {

    Optional<Transferencia> findByIdAndUsuarioId(Integer id, Integer usuarioId);

    /** Transferências do usuário no período (painel: últimos dias). */
    @Query("""
            select t from Transferencia t join fetch t.origem join fetch t.destino
             where t.usuarioId = :usuarioId and t.data between :de and :ate
            """)
    List<Transferencia> doUsuario(@Param("usuarioId") Integer usuarioId, @Param("de") LocalDate de, @Param("ate") LocalDate ate);

    /** Lista de Lançamentos: busca na descrição e nos nomes das contas (sem filtro = "%"). */
    @Query("""
            select t from Transferencia t join fetch t.origem o join fetch t.destino d
             where t.usuarioId = :usuarioId and t.data between :de and :ate
               and (lower(coalesce(t.descricao, 'transferência')) like :busca
                    or lower(o.nome) like :busca or lower(d.nome) like :busca)
            """)
    List<Transferencia> paraLista(
            @Param("usuarioId") Integer usuarioId, @Param("de") LocalDate de, @Param("ate") LocalDate ate,
            @Param("busca") String busca);

    @Query("""
            select t from Transferencia t join fetch t.origem join fetch t.destino
             where (t.origem.id = :contaId or t.destino.id = :contaId) and t.data between :de and :ate
            """)
    List<Transferencia> daConta(@Param("contaId") Integer contaId, @Param("de") LocalDate de, @Param("ate") LocalDate ate);
}
