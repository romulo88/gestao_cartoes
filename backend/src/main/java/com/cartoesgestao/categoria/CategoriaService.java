package com.cartoesgestao.categoria;

import com.cartoesgestao.categoria.dto.CategoriaRequest;
import com.cartoesgestao.categoria.dto.CategoriaResponse;
import com.cartoesgestao.categoria.dto.SugestaoCategoriaResponse;
import com.cartoesgestao.common.ConflictException;
import com.cartoesgestao.common.InvalidRequestException;
import com.cartoesgestao.common.ResourceNotFoundException;
import com.cartoesgestao.compra.CompraRepository;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoriaService {

    /** Categorias de despesa com que toda conta nova começa (nome, cor). O usuário edita à vontade. */
    private static final List<String[]> PADRAO = List.of(
            new String[] {"Alimentação", "#eb6834"},
            new String[] {"Mercado", "#008300"},
            new String[] {"Transporte", "#2a78d6"},
            new String[] {"Saúde", "#e34948"},
            new String[] {"Casa", "#eda100"},
            new String[] {"Assinaturas", "#6250d6"},
            new String[] {"Compras", "#e87ba4"},
            new String[] {"Lazer", "#1baf7a"},
            new String[] {"Educação", "#64748b"},
            new String[] {"Outros", "#94a3b8"});

    /** Categorias de receita padrão (as mesmas que a V4 criou para quem já tinha conta). */
    private static final List<String[]> PADRAO_RECEITA = List.of(
            new String[] {"Salário", "#1baf7a"},
            new String[] {"Extra", "#2a78d6"},
            new String[] {"Rendimentos", "#eda100"},
            new String[] {"Outros", "#94a3b8"});

    /** Teto por usuário e tipo (padrão + 5 de despesa, padrão + 2 de receita: 21 no total).
     * Decisão do Romulo: poucas categorias, para ninguém ficar granular demais e desistir de
     * classificar. Vale só para criar: quem já tinha mais continua com elas. */
    static final int MAX_DESPESA = 15;
    static final int MAX_RECEITA = 6;

    static int maximo(TipoCategoria tipo) {
        return tipo == TipoCategoria.RECEITA ? MAX_RECEITA : MAX_DESPESA;
    }

    /** Quantas compras recentes a sugestão olha - de sobra para aprender o padrão. */
    private static final int HISTORICO_SUGESTAO = 1000;

    private final CategoriaRepository repository;
    private final CompraRepository compraRepository;

    public CategoriaService(CategoriaRepository repository, CompraRepository compraRepository) {
        this.repository = repository;
        this.compraRepository = compraRepository;
    }

    /** Categoria sugerida para uma descrição (histórico → palavras-chave → "Outros"). Só despesas. */
    @Transactional(readOnly = true)
    public SugestaoCategoriaResponse sugerir(Integer usuarioId, String descricao) {
        List<Categoria> categorias = repository.findByUsuarioIdAndTipoOrderByNomeAsc(usuarioId, TipoCategoria.DESPESA);
        List<RegraSugestao.Anterior> historico = compraRepository
                .historicoDeCategorias(usuarioId, PageRequest.of(0, HISTORICO_SUGESTAO)).stream()
                .map(l -> new RegraSugestao.Anterior((String) l[0], (Integer) l[1]))
                .toList();
        RegraSugestao.Sugestao s = RegraSugestao.sugerir(
                descricao,
                historico,
                categorias.stream().map(c -> new RegraSugestao.CategoriaNome(c.getId(), c.getNome())).toList());
        if (s == null) return new SugestaoCategoriaResponse(null, null);
        CategoriaResponse cat = categorias.stream()
                .filter(c -> c.getId().equals(s.categoriaId()))
                .findFirst()
                .map(CategoriaResponse::de)
                .orElse(null);
        return new SugestaoCategoriaResponse(cat, cat == null ? null : s.origem().name().toLowerCase());
    }

    @Transactional
    public void criarPadrao(Integer usuarioId) {
        for (String[] p : PADRAO) salvarNova(usuarioId, p[0], p[1], TipoCategoria.DESPESA);
        for (String[] p : PADRAO_RECEITA) salvarNova(usuarioId, p[0], p[1], TipoCategoria.RECEITA);
    }

    private void salvarNova(Integer usuarioId, String nome, String cor, TipoCategoria tipo) {
        Categoria c = new Categoria();
        c.setUsuarioId(usuarioId);
        c.setNome(nome);
        c.setCor(cor);
        c.setTipo(tipo);
        repository.save(c);
    }

    /** Todas (despesa e receita); o frontend separa pelo {@code tipo}. */
    @Transactional(readOnly = true)
    public List<CategoriaResponse> listar(Integer usuarioId) {
        return repository.findByUsuarioIdOrderByNomeAsc(usuarioId).stream().map(CategoriaResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public Categoria buscar(Integer usuarioId, Integer id) {
        return repository.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Categoria não encontrada"));
    }

    /** Categoria que precisa ser do tipo certo (compra de cartão só aceita despesa, etc.). */
    @Transactional(readOnly = true)
    public Categoria buscar(Integer usuarioId, Integer id, TipoCategoria tipo) {
        Categoria c = buscar(usuarioId, id);
        if (c.getTipo() != tipo) {
            throw new InvalidRequestException(tipo == TipoCategoria.RECEITA
                    ? "Escolha uma categoria de receita"
                    : "Escolha uma categoria de despesa");
        }
        return c;
    }

    @Transactional
    public CategoriaResponse criar(Integer usuarioId, CategoriaRequest req) {
        TipoCategoria tipo = req.tipo() == null ? TipoCategoria.DESPESA : req.tipo();
        if (repository.countByUsuarioIdAndTipo(usuarioId, tipo) >= maximo(tipo)) {
            throw new InvalidRequestException("Limite de " + maximo(tipo) + " categorias de "
                    + (tipo == TipoCategoria.RECEITA ? "receita" : "despesa")
                    + ". Exclua ou reaproveite alguma antes de criar outra.");
        }
        if (repository.existsByUsuarioIdAndTipoAndNomeIgnoreCase(usuarioId, tipo, req.nome().trim())) {
            throw new ConflictException("Você já tem uma categoria com esse nome");
        }
        Categoria c = new Categoria();
        c.setUsuarioId(usuarioId);
        c.setTipo(tipo);
        aplicar(c, req);
        return CategoriaResponse.de(repository.save(c));
    }

    /** O tipo não muda depois de criada (compras e movimentos já apontam para ela). */
    @Transactional
    public CategoriaResponse atualizar(Integer usuarioId, Integer id, CategoriaRequest req) {
        Categoria c = buscar(usuarioId, id);
        if (repository.existsByUsuarioIdAndTipoAndNomeIgnoreCaseAndIdNot(usuarioId, c.getTipo(), req.nome().trim(), id)) {
            throw new ConflictException("Você já tem uma categoria com esse nome");
        }
        aplicar(c, req);
        return CategoriaResponse.de(c);
    }

    /** As compras e movimentos da categoria ficam "sem categoria" (ON DELETE SET NULL no banco). */
    @Transactional
    public void excluir(Integer usuarioId, Integer id) {
        repository.delete(buscar(usuarioId, id));
    }

    private void aplicar(Categoria c, CategoriaRequest req) {
        c.setNome(req.nome().trim());
        c.setCor(req.cor() != null ? req.cor() : "#64748b");
        // Limite mensal só faz sentido para despesa.
        c.setLimiteMensal(c.getTipo() == TipoCategoria.RECEITA ? null : req.limiteMensal());
    }
}
