package com.cartoesgestao.movimento;

import com.cartoesgestao.categoria.Categoria;
import com.cartoesgestao.conta.Conta;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** Conta fixa (salário, aluguel, luz...): gera um movimento PENDENTE por mês. */
@Entity
@Table(name = "movimentos_recorrentes")
@Getter
@Setter
public class MovimentoRecorrente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_movimento_recorrente")
    private Integer id;

    @Column(name = "usuario_id", nullable = false)
    private Integer usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private TipoMovimento tipo;

    @Column(nullable = false, length = 160)
    private String descricao;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id")
    private Categoria categoria;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(name = "dia_vencimento", nullable = false)
    private Short diaVencimento;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conta_id")
    private Conta conta;

    /** Primeiro mês (dia 1). */
    @Column(nullable = false)
    private LocalDate inicio;

    /** Último mês (dia 1), inclusive. Nulo = sem fim. */
    @Column
    private LocalDate fim;

    /** Último mês já gerado (dia 1). */
    @Column(name = "gerado_ate")
    private LocalDate geradoAte;

    @Column(nullable = false)
    private Boolean ativa = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
