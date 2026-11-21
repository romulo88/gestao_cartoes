package com.cartoesgestao.conta;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContaRepository extends JpaRepository<Conta, Integer> {

    List<Conta> findByUsuarioIdOrderByAtivaDescNomeAsc(Integer usuarioId);

    Optional<Conta> findByIdAndUsuarioId(Integer id, Integer usuarioId);

    Optional<Conta> findByUsuarioIdAndPadraoTrue(Integer usuarioId);

    boolean existsByUsuarioIdAndNomeIgnoreCase(Integer usuarioId, String nome);

    boolean existsByUsuarioIdAndNomeIgnoreCaseAndIdNot(Integer usuarioId, String nome, Integer id);

    long countByUsuarioId(Integer usuarioId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Conta c set c.padrao = false where c.usuarioId = :usuarioId and c.padrao = true")
    void limparPadrao(@Param("usuarioId") Integer usuarioId);

    /** Data mais antiga de saldo inicial: antes dela nada é "controlado" (não fica atrasado). */
    @Query("select min(c.dataSaldoInicial) from Conta c where c.usuarioId = :usuarioId")
    LocalDate inicioDoControle(@Param("usuarioId") Integer usuarioId);

    /**
     * Saldo de cada conta do usuário no fim do dia {@code ate}: [id_conta, saldo]. Só conta o
     * que aconteceu a partir da data do saldo inicial. Pago/recebido usa a data do pagamento,
     * não o vencimento.
     */
    @Query(nativeQuery = true, value = """
            SELECT c.id_conta,
                   c.saldo_inicial
                   + COALESCE((SELECT SUM(CASE WHEN m.tipo = 'RECEITA' THEN m.valor ELSE -m.valor END)
                                 FROM movimentos m
                                WHERE m.conta_id = c.id_conta AND m.pago_em IS NOT NULL
                                  AND m.pago_em BETWEEN c.data_saldo_inicial AND :ate), 0)
                   - COALESCE((SELECT SUM(p.valor) FROM pagamentos_fatura p
                                WHERE p.conta_id = c.id_conta
                                  AND p.data_pagamento BETWEEN c.data_saldo_inicial AND :ate), 0)
                   + COALESCE((SELECT SUM(t.valor) FROM transferencias t
                                WHERE t.conta_destino_id = c.id_conta
                                  AND t.data BETWEEN c.data_saldo_inicial AND :ate), 0)
                   - COALESCE((SELECT SUM(t.valor) FROM transferencias t
                                WHERE t.conta_origem_id = c.id_conta
                                  AND t.data BETWEEN c.data_saldo_inicial AND :ate), 0)
                   + COALESCE((SELECT SUM(a.diferenca) FROM ajustes_saldo a
                                WHERE a.conta_id = c.id_conta
                                  AND a.data BETWEEN c.data_saldo_inicial AND :ate), 0)
              FROM contas c
             WHERE c.usuario_id = :usuarioId
            """)
    List<Object[]> saldos(@Param("usuarioId") Integer usuarioId, @Param("ate") LocalDate ate);

    /** Conta tem algo que entra no saldo (aí não pode ser excluída, só desativada). */
    @Query(nativeQuery = true, value = """
            SELECT EXISTS (SELECT 1 FROM movimentos WHERE conta_id = :id AND pago_em IS NOT NULL)
                OR EXISTS (SELECT 1 FROM pagamentos_fatura WHERE conta_id = :id)
                OR EXISTS (SELECT 1 FROM transferencias WHERE conta_origem_id = :id OR conta_destino_id = :id)
                OR EXISTS (SELECT 1 FROM ajustes_saldo WHERE conta_id = :id)
            """)
    boolean temHistorico(@Param("id") Integer id);
}
