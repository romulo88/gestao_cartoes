package com.cartoesgestao.usuario;

import com.cartoesgestao.categoria.CategoriaService;
import com.cartoesgestao.conta.ContaService;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Volta a conta ao estado de recém-criada: apaga tudo o que a pessoa cadastrou e recria as
 * categorias padrão e a Carteira. O cadastro (nome, e-mail, senha), o prazo de acesso e os aparelhos
 * conectados ficam. Hoje só a Administração usa; não depende de admin para poder ser
 * oferecida ao próprio usuário depois.
 */
@Service
public class LimpezaDadosService {

    /**
     * Quem referencia vem antes de quem é referenciado (cartões e contas têm FKs sem cascata).
     * As parcelas saem junto com as compras (cascata). Tabela nova com dados do usuário
     * precisa entrar aqui.
     */
    private static final List<String> TABELAS = List.of(
            "pagamentos_fatura",
            "transferencias",
            "ajustes_saldo",
            "movimentos",
            "movimentos_recorrentes",
            "compras",
            "recorrencias",
            "cartoes",
            "contas",
            "categorias",
            "compartilhamentos");

    private final EntityManager em;
    private final CategoriaService categoriaService;
    private final ContaService contaService;

    public LimpezaDadosService(EntityManager em, CategoriaService categoriaService, ContaService contaService) {
        this.em = em;
        this.categoriaService = categoriaService;
        this.contaService = contaService;
    }

    /** Tudo ou nada: se qualquer passo falhar, nada é apagado. */
    @Transactional
    public void zerar(Integer usuarioId) {
        for (String tabela : TABELAS) {
            em.createNativeQuery("delete from " + tabela + " where usuario_id = :id")
                    .setParameter("id", usuarioId)
                    .executeUpdate();
        }
        categoriaService.criarPadrao(usuarioId);
        contaService.criarCarteira(usuarioId);
    }
}
