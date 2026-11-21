package com.cartoesgestao.conta;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AjusteSaldoRepository extends JpaRepository<AjusteSaldo, Integer> {

    List<AjusteSaldo> findByContaIdAndDataBetween(Integer contaId, LocalDate de, LocalDate ate);

    Optional<AjusteSaldo> findByIdAndUsuarioId(Integer id, Integer usuarioId);
}
