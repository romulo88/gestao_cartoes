package com.cartoesgestao.auth;

import com.cartoesgestao.auth.dto.CadastroRequest;
import com.cartoesgestao.auth.dto.CadastroResponse;
import com.cartoesgestao.auth.dto.LoginRequest;
import com.cartoesgestao.auth.dto.SessaoResponse;
import com.cartoesgestao.auth.dto.TrocarSenhaRequest;
import com.cartoesgestao.categoria.CategoriaService;
import com.cartoesgestao.conta.ContaService;
import com.cartoesgestao.common.ConflictException;
import com.cartoesgestao.common.ForbiddenException;
import com.cartoesgestao.common.InvalidRequestException;
import com.cartoesgestao.common.ResourceNotFoundException;
import com.cartoesgestao.common.UnauthorizedException;
import com.cartoesgestao.security.JwtService;
import com.cartoesgestao.usuario.RegraAcesso;
import com.cartoesgestao.usuario.Usuario;
import com.cartoesgestao.usuario.UsuarioRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CategoriaService categoriaService;
    private final ContaService contaService;
    private final AparelhoService aparelhoService;
    private final ConfirmacaoEmailService confirmacaoEmailService;

    public AuthService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            CategoriaService categoriaService,
            ContaService contaService,
            AparelhoService aparelhoService,
            ConfirmacaoEmailService confirmacaoEmailService) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.categoriaService = categoriaService;
        this.contaService = contaService;
        this.aparelhoService = aparelhoService;
        this.confirmacaoEmailService = confirmacaoEmailService;
    }

    /**
     * Autocadastro aberto (é um SaaS): cria a conta com as categorias padrão e a Carteira e manda o link de
     * confirmação. NÃO loga: a conta só entra depois de confirmar o e-mail (V12). E-mail já
     * cadastrado mas nunca confirmado: aceita de novo (nome e senha novos) e reenvia o link -
     * senão quem digitou o e-mail de outra pessoa travaria aquele e-mail para sempre.
     */
    @Transactional
    public CadastroResponse cadastrar(CadastroRequest req) {
        String email = req.email().trim().toLowerCase();
        Usuario usuario = usuarioRepository.findByEmail(email).orElse(null);
        if (usuario != null && usuario.isEmailConfirmado()) {
            throw new ConflictException("Já existe uma conta com esse e-mail");
        }
        boolean nova = usuario == null;
        if (nova) {
            usuario = new Usuario();
            usuario.setEmail(email);
            usuario.setAcessoAte(RegraAcesso.fimDoTeste(LocalDate.now()));
        }
        usuario.setNome(req.nome().trim());
        usuario.setSenhaHash(passwordEncoder.encode(req.senha()));
        usuarioRepository.save(usuario);
        if (nova) {
            categoriaService.criarPadrao(usuario.getId());
            contaService.criarCarteira(usuario.getId());
        }
        confirmacaoEmailService.enviar(usuario);
        return new CadastroResponse(email);
    }

    /** Link do e-mail aberto: confirma e já entra (sem "Manter conectado"). */
    @Transactional
    public SessaoResponse confirmarEmail(String token) {
        Usuario usuario = confirmacaoEmailService.confirmar(token);
        if (usuario.isBloqueado()) throw new ForbiddenException(CONTA_BLOQUEADA);
        usuario.setUltimoLogin(LocalDateTime.now());
        return sessao(usuario, null, null);
    }

    /** Com {@code manterConectado}, devolve também o token de aparelho (só nesta resposta). */
    @Transactional
    public SessaoResponse login(LoginRequest req, String userAgent) {
        Usuario usuario = usuarioRepository.findByEmail(req.email().trim())
                .filter(u -> passwordEncoder.matches(req.senha(), u.getSenhaHash()))
                // Mesma mensagem para e-mail inexistente e senha errada: não revela quem tem conta.
                .orElseThrow(() -> new UnauthorizedException("E-mail ou senha inválidos"));
        // Só depois da senha certa (senão revelaria que a conta existe). Acesso VENCIDO entra
        // normalmente: o frontend leva para a tela de renovação (acessoVencido na resposta).
        if (usuario.isBloqueado()) throw new ForbiddenException(CONTA_BLOQUEADA);
        if (!usuario.isEmailConfirmado()) throw new EmailNaoConfirmadoException();
        usuario.setUltimoLogin(LocalDateTime.now());
        if (Boolean.TRUE.equals(req.manterConectado())) {
            AparelhoService.Conectado c = aparelhoService.conectar(usuario.getId(), userAgent);
            return sessao(usuario, c.token(), c.aparelho().getId());
        }
        return sessao(usuario, null, null);
    }

    /** Também é o "Já paguei, verificar" da tela de renovação: devolve o prazo atualizado. */
    @Transactional(readOnly = true)
    public SessaoResponse renovar(Integer usuarioId) {
        return sessao(buscar(usuarioId), null, null);
    }

    /** Token de acesso novo a partir do token de aparelho ("Manter conectado"). Conta
     * bloqueada não chega aqui na prática (bloquear apaga os aparelhos), mas confere. */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public SessaoResponse renovarPorAparelho(String tokenAparelho) {
        AparelhoConectado a = aparelhoService.usar(tokenAparelho);
        Usuario u = buscar(a.getUsuarioId());
        if (u.isBloqueado()) throw new UnauthorizedException(CONTA_BLOQUEADA);
        return sessao(u, null, a.getId());
    }

    public static final String CONTA_BLOQUEADA = "Sua conta está bloqueada. Fale com a Romtech para saber mais.";

    /** Trocar a senha desconecta todos os aparelhos com "Manter conectado" (inclusive este:
     * ele segue logado até a inatividade, depois pede a senha nova). */
    @Transactional
    public void trocarSenha(Integer usuarioId, TrocarSenhaRequest req) {
        Usuario usuario = buscar(usuarioId);
        if (!passwordEncoder.matches(req.senhaAtual(), usuario.getSenhaHash())) {
            throw new InvalidRequestException("Senha atual incorreta");
        }
        usuario.setSenhaHash(passwordEncoder.encode(req.novaSenha()));
        aparelhoService.desconectarTodos(usuarioId);
    }

    private Usuario buscar(Integer usuarioId) {
        return usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));
    }

    private SessaoResponse sessao(Usuario u, String tokenAparelho, Integer aparelhoId) {
        return new SessaoResponse(jwtService.gerarToken(u), u.getId(), u.getNome(), u.getEmail(), tokenAparelho, aparelhoId,
                u.isAdmin(), u.getAcessoAte(), u.acessoVencido(LocalDate.now()));
    }
}
