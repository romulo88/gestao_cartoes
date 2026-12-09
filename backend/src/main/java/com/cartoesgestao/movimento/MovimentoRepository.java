package com.cartoesgestao.movimento;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MovimentoRepository extends JpaRepository<Movimento, Integer> {

    @EntityGraph(attributePaths = {"categoria", "conta"})
    Optional<Movimento> findByIdAndUsuarioId(Integer id, Integer usuarioId);

    /** Movimentos que vencem no período (a tela do mês). */
    @EntityGraph(attributePaths = {"categoria", "conta"})
    @Query("""
            select m from Movimento m
             where m.usuarioId = :usuarioId and m.vencimento between :de and :ate
             order by m.vencimento asc, m.id asc
            """)
    List<Movimento> doPeriodo(@Param("usuarioId") Integer usuarioId, @Param("de") LocalDate de, @Param("ate") LocalDate ate);

    /** Pendentes com vencimento no período (atrasados, próximos dias, saldo previsto). */
    @EntityGraph(attributePaths = {"categoria", "conta"})
    @Query("""
            select m from Movimento m
             where m.usuarioId = :usuarioId and m.pagoEm is null and m.vencimento between :de and :ate
             order by m.vencimento asc, m.id asc
            """)
    List<Movimento> pendentes(@Param("usuarioId") Integer usuarioId, @Param("de") LocalDate de, @Param("ate") LocalDate ate);

    /** Pagos/recebidos pelo usuário no período, em qualquer conta (painel: últimos dias). */
    @EntityGraph(attributePaths = {"categoria", "conta"})
    @Query("""
            select m from Movimento m
             where m.usuarioId = :usuarioId and m.pagoEm is not null and m.pagoEm between :de and :ate
            """)
    List<Movimento> pagosDoUsuario(@Param("usuarioId") Integer usuarioId, @Param("de") LocalDate de, @Param("ate") LocalDate ate);

    /**
     * Débito/Pix: despesas avulsas (sem conta fixa) para a lista de Lançamentos. Sem filtro =
     * {@code todasCategorias} true, período 1900..9999 e busca "%" (evita parâmetro nulo no Postgres).
     */
    @EntityGraph(attributePaths = {"categoria", "conta"})
    @Query("""
            select m from Movimento m
             where m.usuarioId = :usuarioId and m.tipo = com.cartoesgestao.movimento.TipoMovimento.DESPESA
               and m.recorrenteId is null
               and m.vencimento between :de and :ate
               and (:todasCategorias = true or m.categoria.id = :categoriaId)
               and lower(m.descricao) like :busca
            """)
    List<Movimento> despesasAvulsas(
            @Param("usuarioId") Integer usuarioId, @Param("de") LocalDate de, @Param("ate") LocalDate ate,
            @Param("todasCategorias") boolean todasCategorias, @Param("categoriaId") Integer categoriaId,
            @Param("busca") String busca);

    /** Pagos/recebidos numa conta no período (extrato). */
    @EntityGraph(attributePaths = {"categoria"})
    @Query("""
            select m from Movimento m
             where m.conta.id = :contaId and m.pagoEm is not null and m.pagoEm between :de and :ate
            """)
    List<Movimento> pagosDaConta(@Param("contaId") Integer contaId, @Param("de") LocalDate de, @Param("ate") LocalDate ate);

    /** Pendentes gerados por uma conta fixa a partir de um mês (para acompanhar a edição dela). */
    @Query("""
            select m from Movimento m
             where m.recorrenteId = :recorrenteId and m.pagoEm is null and m.mesRecorrente >= :desde
            """)
    List<Movimento> pendentesDaRecorrente(@Param("recorrenteId") Integer recorrenteId, @Param("desde") LocalDate desde);

    /** Apaga os pendentes de uma conta fixa DEPOIS de um mês (encerrada/pausada/excluída). */
    @Modifying(flushAutomatically = true)
    @Query("""
            delete from Movimento m
             where m.recorrenteId = :recorrenteId and m.pagoEm is null and m.mesRecorrente > :depoisDe
            """)
    int apagarPendentesDepoisDe(@Param("recorrenteId") Integer recorrenteId, @Param("depoisDe") LocalDate depoisDe);
}
