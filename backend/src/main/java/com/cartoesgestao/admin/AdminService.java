package com.cartoesgestao.admin;

import com.cartoesgestao.assinatura.AssinaturaController;
import com.cartoesgestao.auth.AparelhoService;
import com.cartoesgestao.auth.ConfirmacaoEmailService;
import com.cartoesgestao.common.ForbiddenException;
import com.cartoesgestao.common.InvalidRequestException;
import com.cartoesgestao.common.ResourceNotFoundException;
import com.cartoesgestao.usuario.LimpezaDadosService;
import com.cartoesgestao.usuario.RegraAcesso;
import com.cartoesgestao.usuario.Usuario;
import com.cartoesgestao.usuario.UsuarioRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administração das contas (só o dono do sistema, {@code usuarios.admin}). De propósito NÃO
 * mostra nada financeiro de ninguém: só dados da conta e contagens (decisão do Romulo).
 */
@Service
public class AdminService {

    /** NAO_CONFIRMADO = cadastrou e ainda não abriu o link do e-mail (não entra). */
    public enum Situacao { ATIVO, VENCIDO, BLOQUEADO, NAO_CONFIRMADO }

    public record UsuarioAdminResponse(
            Integer id,
            String codigo,
            String nome,
            String email,
            LocalDateTime criadoEm,
            LocalDateTime ultimoLogin,
            boolean admin,
            Situacao situacao,
            LocalDateTime emailConfirmadoEm,
            LocalDateTime bloqueadoEm,
            LocalDate acessoAte,
            Long diasRestantes,
            long cartoes,
            long lancamentos,
            long aparelhos) {
    }

    private final UsuarioRepository usuarioRepository;
    private final AparelhoService aparelhoService;
    private final ConfirmacaoEmailService confirmacaoEmailService;
    private final LimpezaDadosService limpezaDadosService;
    private final EntityManager em;

    public AdminService(
            UsuarioRepository usuarioRepository,
            AparelhoService aparelhoService,
            ConfirmacaoEmailService confirmacaoEmailService,
            LimpezaDadosService limpezaDadosService,
            EntityManager em) {
        this.limpezaDadosService = limpezaDadosService;
        this.confirmacaoEmailService = confirmacaoEmailService;
        this.usuarioRepository = usuarioRepository;
        this.aparelhoService = aparelhoService;
        this.em = em;
    }

    /** Confere NO BANCO (não no token): tirar o admin vale na hora. */
    @Transactional(readOnly = true)
    public void exigirAdmin(Integer usuarioId) {
        boolean admin = usuarioRepository.findById(usuarioId).map(Usuario::isAdmin).orElse(false);
        if (!admin) throw new ForbiddenException("Área restrita ao administrador do sistema");
    }

    @Transactional(readOnly = true)
    public List<UsuarioAdminResponse> listar() {
        Map<Integer, Long> cartoes = contar("select c.usuarioId, count(c) from Cartao c group by c.usuarioId");
        Map<Integer, Long> compras = contar("select c.usuarioId, count(c) from Compra c group by c.usuarioId");
        Map<Integer, Long> movimentos = contar("select m.usuarioId, count(m) from Movimento m group by m.usuarioId");
        Map<Integer, Long> aparelhos = contar("select a.usuarioId, count(a) from AparelhoConectado a group by a.usuarioId");
        LocalDate hoje = LocalDate.now();
        return usuarioRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
                .map(u -> new UsuarioAdminResponse(
                        u.getId(),
                        AssinaturaController.codigo(u.getId()),
                        u.getNome(),
                        u.getEmail(),
                        u.getCreatedAt(),
                        u.getUltimoLogin(),
                        u.isAdmin(),
                        u.isBloqueado() ? Situacao.BLOQUEADO
                                : !u.isEmailConfirmado() ? Situacao.NAO_CONFIRMADO
                                : u.acessoVencido(hoje) ? Situacao.VENCIDO : Situacao.ATIVO,
                        u.getEmailConfirmadoEm(),
                        u.getBloqueadoEm(),
                        u.getAcessoAte(),
                        RegraAcesso.diasRestantes(u.getAcessoAte(), hoje),
                        cartoes.getOrDefault(u.getId(), 0L),
                        compras.getOrDefault(u.getId(), 0L) + movimentos.getOrDefault(u.getId(), 0L),
                        aparelhos.getOrDefault(u.getId(), 0L)))
                .toList();
    }

    /** A pessoa não recebeu o e-mail (spam, caixa cheia) e confirmou por outro meio: libera à mão. */
    @Transactional
    public void confirmarEmail(Integer id) {
        confirmacaoEmailService.marcarConfirmado(buscar(id));
    }

    /** Manda o link de novo (respeita o limite de 3 por hora). */
    @Transactional
    public void reenviarConfirmacao(Integer id) {
        confirmacaoEmailService.enviar(buscar(id));
    }

    /** Data escolhida à mão (null = sem prazo). Pode ser no passado: vence na hora. */
    @Transactional
    public void definirAcesso(Integer id, LocalDate acessoAte) {
        buscar(id).setAcessoAte(acessoAte);
    }

    /** Pix conferido: +1 ano a partir do fim atual (se ainda vale) ou de hoje. */
    @Transactional
    public LocalDate maisUmAno(Integer id) {
        Usuario u = buscar(id);
        u.setAcessoAte(RegraAcesso.maisUmAno(u.getAcessoAte(), LocalDate.now()));
        return u.getAcessoAte();
    }

    /** Não entra mais; os aparelhos com "Manter conectado" caem na hora. Nada é apagado. */
    @Transactional
    public void bloquear(Integer adminId, Integer id) {
        Usuario u = alvoDeAcaoDrastica(adminId, id, "bloquear");
        if (!u.isBloqueado()) u.setBloqueadoEm(LocalDateTime.now());
        aparelhoService.desconectarTodos(id);
    }

    @Transactional
    public void desbloquear(Integer id) {
        buscar(id).setBloqueadoEm(null);
    }

    /** Apaga a conta e TUDO dela (FKs ON DELETE CASCADE). Exige o e-mail da conta como
     * confirmação, para não apagar a pessoa errada por um clique. */
    @Transactional
    public void excluir(Integer adminId, Integer id, String emailConfirmacao) {
        Usuario u = alvoDeAcaoDrastica(adminId, id, "excluir");
        if (emailConfirmacao == null || !u.getEmail().equalsIgnoreCase(emailConfirmacao.trim())) {
            throw new InvalidRequestException("Digite o e-mail da conta para confirmar a exclusão");
        }
        em.createNativeQuery("delete from usuarios where id_usuario = :id").setParameter("id", id).executeUpdate();
    }

    /** Apaga os dados e mantém a conta e o prazo. Mesma confirmação da exclusão (e-mail digitado). */
    @Transactional
    public void zerarDados(Integer adminId, Integer id, String emailConfirmacao) {
        if (id.equals(adminId)) throw new InvalidRequestException("Você não pode zerar os dados da sua própria conta");
        Usuario u = alvoDeAcaoDrastica(adminId, id, "zerar os dados de");
        if (emailConfirmacao == null || !u.getEmail().equalsIgnoreCase(emailConfirmacao.trim())) {
            throw new InvalidRequestException("Digite o e-mail da conta para confirmar");
        }
        limpezaDadosService.zerar(id);
    }

    private Usuario alvoDeAcaoDrastica(Integer adminId, Integer id, String acao) {
        if (id.equals(adminId)) throw new InvalidRequestException("Você não pode " + acao + " a sua própria conta");
        Usuario u = buscar(id);
        if (u.isAdmin()) throw new InvalidRequestException("Não dá para " + acao + " uma conta de administrador");
        return u;
    }

    private Usuario buscar(Integer id) {
        return usuarioRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));
    }

    private Map<Integer, Long> contar(String jpql) {
        Map<Integer, Long> mapa = new HashMap<>();
        for (Object[] linha : em.createQuery(jpql, Object[].class).getResultList()) {
            mapa.put((Integer) linha[0], (Long) linha[1]);
        }
        return mapa;
    }
}
