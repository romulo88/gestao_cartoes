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

/** Receita ou despesa de conta (não de cartão). {@code pagoEm} nulo = pendente. */
@Entity
@Table(name = "movimentos")
@Getter
@Setter
public class Movimento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_movimento")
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

    @Column(nullable = false)
    private LocalDate vencimento;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conta_id")
    private Conta conta;

    @Column(name = "pago_em")
    private LocalDate pagoEm;

    @Column(name = "recorrente_id")
    private Integer recorrenteId;

    @Column(name = "mes_recorrente")
    private LocalDate mesRecorrente;

    @Column(length = 500)
    private String observacao;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
