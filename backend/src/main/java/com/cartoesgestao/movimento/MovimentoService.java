package com.cartoesgestao.movimento;

import com.cartoesgestao.categoria.CategoriaService;
import com.cartoesgestao.categoria.TipoCategoria;
import com.cartoesgestao.common.InvalidRequestException;
import com.cartoesgestao.common.ResourceNotFoundException;
import com.cartoesgestao.conta.Conta;
import com.cartoesgestao.conta.ContaService;
import com.cartoesgestao.movimento.dto.MovimentoDtos.MovimentoRequest;
import com.cartoesgestao.movimento.dto.MovimentoDtos.MovimentoResponse;
import com.cartoesgestao.movimento.dto.MovimentoDtos.PagarRequest;
import com.cartoesgestao.movimento.dto.MovimentoDtos.RecorrenteRequest;
import com.cartoesgestao.movimento.dto.MovimentoDtos.RecorrenteResponse;
import com.cartoesgestao.orcamento.RegraOrcamento;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MovimentoService {

    private static final Logger log = LoggerFactory.getLogger(MovimentoService.class);

    private final MovimentoRepository repository;
    private final MovimentoRecorrenteRepository recorrenteRepository;
    private final CategoriaService categoriaService;
    private final ContaService contaService;

    public MovimentoService(
            MovimentoRepository repository,
            MovimentoRecorrenteRepository recorrenteRepository,
            CategoriaService categoriaService,
            ContaService contaService) {
        this.repository = repository;
        this.recorrenteRepository = recorrenteRepository;
        this.categoriaService = categoriaService;
        this.contaService = contaService;
    }

    // ---------- Movimentos ----------

    @Transactional
    public MovimentoResponse criar(Integer usuarioId, MovimentoRequest req) {
        Movimento m = new Movimento();
        m.setUsuarioId(usuarioId);
        aplicar(usuarioId, m, req);
        return resposta(usuarioId, repository.save(m));
    }

    /** Editar um mês de conta fixa muda só aquele mês (ex.: valor da luz). */
    @Transactional
    public MovimentoResponse atualizar(Integer usuarioId, Integer id, MovimentoRequest req) {
        Movimento m = carregar(usuarioId, id);
        aplicar(usuarioId, m, req);
        return resposta(usuarioId, m);
    }

    /** Excluir um mês de conta fixa não faz ele voltar (a conta fixa já marcou o mês como gerado). */
    @Transactional
    public void excluir(Integer usuarioId, Integer id) {
        repository.delete(carregar(usuarioId, id));
    }

    @Transactional
    public MovimentoResponse pagar(Integer usuarioId, Integer id, PagarRequest req) {
        Movimento m = carregar(usuarioId, id);
        Conta conta = req.contaId() != null ? contaService.buscar(usuarioId, req.contaId())
                : m.getConta() != null ? m.getConta()
                : contaService.padrao(usuarioId).orElseThrow(this::semConta);
        m.setConta(conta);
        m.setPagoEm(req.data());
        if (req.valor() != null) m.setValor(req.valor());
        return resposta(usuarioId, m);
    }

    @Transactional
    public MovimentoResponse desfazerPagamento(Integer usuarioId, Integer id) {
        Movimento m = carregar(usuarioId, id);
        if (m.getRecorrenteId() == null) {
            throw new InvalidRequestException("Lançamento avulso entra na própria data; para desfazer, exclua ou edite");
        }
        m.setPagoEm(null);
        return resposta(usuarioId, m);
    }

    private Movimento carregar(Integer usuarioId, Integer id) {
        return repository.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Lançamento não encontrado"));
    }

    private MovimentoResponse resposta(Integer usuarioId, Movimento m) {
        return MovimentoResponse.de(m, LocalDate.now(), contaService.inicioDoControle(usuarioId));
    }

    private void aplicar(Integer usuarioId, Movimento m, MovimentoRequest req) {
        m.setTipo(req.tipo());
        m.setDescricao(req.descricao().trim());
        m.setCategoria(req.categoriaId() == null ? null
                : categoriaService.buscar(usuarioId, req.categoriaId(), tipoCategoria(req.tipo())));
        m.setValor(req.valor());
        m.setVencimento(req.vencimento());
        Conta conta = req.contaId() != null ? contaService.buscar(usuarioId, req.contaId())
                : contaService.padrao(usuarioId).orElse(null);
        // Avulso (Pix, débito, depósito) acontece na hora: entra no saldo na própria data, sem
        // "Paguei"/"Recebi". Data futura = agendado (entra no saldo quando chegar o dia).
        // Só os meses de conta fixa ficam pendentes esperando a confirmação.
        LocalDate pagoEm = m.getRecorrenteId() == null ? req.vencimento() : req.pagoEm();
        if (pagoEm != null && conta == null) throw semConta();
        m.setConta(conta);
        m.setPagoEm(pagoEm);
        m.setObservacao(req.observacao() == null || req.observacao().isBlank() ? null : req.observacao().trim());
    }

    private InvalidRequestException semConta() {
        return new InvalidRequestException("Cadastre uma conta (em Contas) para registrar o pagamento");
    }

    private static TipoCategoria tipoCategoria(TipoMovimento tipo) {
        return tipo == TipoMovimento.RECEITA ? TipoCategoria.RECEITA : TipoCategoria.DESPESA;
    }

    // ---------- Contas fixas ----------

    @Transactional(readOnly = true)
    public List<RecorrenteResponse> listarRecorrentes(Integer usuarioId) {
        return recorrenteRepository.findByUsuarioIdOrderByAtivaDescTipoAscDescricaoAsc(usuarioId).stream()
                .map(RecorrenteResponse::de)
                .toList();
    }

    /** Cria e já gera o mês atual e o seguinte. */
    @Transactional
    public RecorrenteResponse criarRecorrente(Integer usuarioId, RecorrenteRequest req) {
        MovimentoRecorrente r = new MovimentoRecorrente();
        r.setUsuarioId(usuarioId);
        aplicar(usuarioId, r, req);
        recorrenteRepository.saveAndFlush(r);
        gerar(r, YearMonth.now());
        return RecorrenteResponse.de(r);
    }

    /**
     * Vale daqui para frente: os pendentes já gerados do mês atual em diante acompanham a
     * mudança (valor, dia, conta...); os pagos e os meses passados ficam como estão.
     */
    @Transactional
    public RecorrenteResponse atualizarRecorrente(Integer usuarioId, Integer id, RecorrenteRequest req) {
        MovimentoRecorrente r = carregarRecorrente(usuarioId, id);
        boolean estavaPausada = !r.getAtiva();
        aplicar(usuarioId, r, req);
        YearMonth atual = YearMonth.now();
        if (estavaPausada && r.getAtiva() && r.getGeradoAte() != null && r.getGeradoAte().isBefore(atual.atDay(1))) {
            // Reativada: volta a partir do mês atual, sem criar os meses pausados como atrasados.
            r.setGeradoAte(atual.minusMonths(1).atDay(1));
        }
        // Encerrada/pausada: some o que estava pendente depois do último mês válido.
        LocalDate ultimoValido = !r.getAtiva() ? atual.atDay(1) : r.getFim();
        if (ultimoValido != null) repository.apagarPendentesDepoisDe(r.getId(), ultimoValido);
        for (Movimento m : repository.pendentesDaRecorrente(r.getId(), atual.atDay(1))) {
            copiarPara(r, m, YearMonth.from(m.getMesRecorrente()));
        }
        gerar(r, atual);
        return RecorrenteResponse.de(r);
    }

    /** Os meses já pagos ficam (histórico); os pendentes depois do mês atual somem. */
    @Transactional
    public void excluirRecorrente(Integer usuarioId, Integer id) {
        MovimentoRecorrente r = carregarRecorrente(usuarioId, id);
        repository.apagarPendentesDepoisDe(r.getId(), YearMonth.now().atDay(1));
        recorrenteRepository.delete(r);
    }

    /** Gera os meses pendentes de uma conta fixa (agendador). Trava a linha. */
    @Transactional
    public int gerarPendentes(Integer id) {
        return recorrenteRepository.travar(id).map(r -> gerar(r, YearMonth.now())).orElse(0);
    }

    /** Garante o mês atual e o seguinte de todas as contas fixas do usuário. */
    @Transactional
    public void gerarDoUsuario(Integer usuarioId) {
        YearMonth atual = YearMonth.now();
        for (Integer id : recorrenteRepository.idsParaGerarDoUsuario(usuarioId, atual.plusMonths(1).atDay(1))) {
            recorrenteRepository.travar(id).ifPresent(r -> gerar(r, atual));
        }
    }

    private int gerar(MovimentoRecorrente r, YearMonth atual) {
        if (!r.getAtiva()) return 0;
        List<YearMonth> meses = RegraOrcamento.mesesAGerar(
                YearMonth.from(r.getInicio()),
                r.getFim() == null ? null : YearMonth.from(r.getFim()),
                r.getGeradoAte() == null ? null : YearMonth.from(r.getGeradoAte()),
                atual,
                atual.plusMonths(1));
        for (YearMonth mes : meses) {
            Movimento m = new Movimento();
            m.setUsuarioId(r.getUsuarioId());
            m.setRecorrenteId(r.getId());
            m.setMesRecorrente(mes.atDay(1));
            copiarPara(r, m, mes);
            repository.save(m);
            r.setGeradoAte(mes.atDay(1));
        }
        if (!meses.isEmpty()) log.info("Conta fixa {} gerou {} mês(es)", r.getId(), meses.size());
        return meses.size();
    }

    private static void copiarPara(MovimentoRecorrente r, Movimento m, YearMonth mes) {
        m.setTipo(r.getTipo());
        m.setDescricao(r.getDescricao());
        m.setCategoria(r.getCategoria());
        m.setValor(r.getValor());
        m.setConta(r.getConta());
        m.setVencimento(RegraOrcamento.vencimentoNoMes(mes, r.getDiaVencimento()));
    }

    private MovimentoRecorrente carregarRecorrente(Integer usuarioId, Integer id) {
        return recorrenteRepository.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta fixa não encontrada"));
    }

    private void aplicar(Integer usuarioId, MovimentoRecorrente r, RecorrenteRequest req) {
        YearMonth inicio = req.inicio() != null ? req.inicio() : YearMonth.now();
        if (req.fim() != null && req.fim().isBefore(inicio)) {
            throw new InvalidRequestException("O mês final não pode ser antes do inicial");
        }
        r.setTipo(req.tipo());
        r.setDescricao(req.descricao().trim());
        r.setCategoria(req.categoriaId() == null ? null
                : categoriaService.buscar(usuarioId, req.categoriaId(), tipoCategoria(req.tipo())));
        r.setValor(req.valor());
        r.setDiaVencimento(req.diaVencimento());
        r.setConta(req.contaId() != null ? contaService.buscar(usuarioId, req.contaId())
                : contaService.padrao(usuarioId).orElse(null));
        r.setInicio(inicio.atDay(1));
        r.setFim(req.fim() == null ? null : req.fim().atDay(1));
        r.setAtiva(req.ativa() == null || req.ativa());
    }
}
