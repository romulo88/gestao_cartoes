package com.cartoesgestao.categoria;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, Integer> {

    List<Categoria> findByUsuarioIdOrderByNomeAsc(Integer usuarioId);

    long countByUsuarioIdAndTipo(Integer usuarioId, TipoCategoria tipo);

    List<Categoria> findByUsuarioIdAndTipoOrderByNomeAsc(Integer usuarioId, TipoCategoria tipo);

    Optional<Categoria> findByIdAndUsuarioId(Integer id, Integer usuarioId);

    boolean existsByUsuarioIdAndTipoAndNomeIgnoreCase(Integer usuarioId, TipoCategoria tipo, String nome);

    boolean existsByUsuarioIdAndTipoAndNomeIgnoreCaseAndIdNot(Integer usuarioId, TipoCategoria tipo, String nome, Integer id);
}
