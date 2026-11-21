package com.cartoesgestao.orcamento;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PagamentoFaturaRepository extends JpaRepository<PagamentoFatura, Integer> {

    Optional<PagamentoFatura> findByCartaoIdAndCompetencia(Integer cartaoId, LocalDate competencia);

    @Query("""
            select p from PagamentoFatura p join fetch p.conta join fetch p.cartao
             where p.usuarioId = :usuarioId and p.competencia between :de and :ate
            """)
    List<PagamentoFatura> doPeriodo(@Param("usuarioId") Integer usuarioId, @Param("de") LocalDate de, @Param("ate") LocalDate ate);

    /** Pagamentos feitos pelo usuário no período, pela data do pagamento (painel: últimos dias). */
    @Query("""
            select p from PagamentoFatura p join fetch p.conta join fetch p.cartao
             where p.usuarioId = :usuarioId and p.dataPagamento between :de and :ate
            """)
    List<PagamentoFatura> pagosNoPeriodo(@Param("usuarioId") Integer usuarioId, @Param("de") LocalDate de, @Param("ate") LocalDate ate);

    /** Pagamentos que saíram de uma conta no período (extrato). */
    @Query("""
            select p from PagamentoFatura p join fetch p.cartao
             where p.conta.id = :contaId and p.dataPagamento between :de and :ate
            """)
    List<PagamentoFatura> daConta(@Param("contaId") Integer contaId, @Param("de") LocalDate de, @Param("ate") LocalDate ate);
}
