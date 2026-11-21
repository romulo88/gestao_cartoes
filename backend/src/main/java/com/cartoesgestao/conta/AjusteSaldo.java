package com.cartoesgestao.conta;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

/** "O banco diz X": grava a diferença para o saldo calculado bater. Fora do orçamento. */
@Entity
@Table(name = "ajustes_saldo")
@Getter
@Setter
public class AjusteSaldo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_ajuste")
    private Integer id;

    @Column(name = "usuario_id", nullable = false)
    private Integer usuarioId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conta_id", nullable = false)
    private Conta conta;

    @Column(nullable = false)
    private LocalDate data;

    @Column(name = "saldo_informado", nullable = false, precision = 12, scale = 2)
    private BigDecimal saldoInformado;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal diferenca;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
