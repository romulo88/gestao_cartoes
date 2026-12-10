package com.cartoesgestao.auth;

import com.cartoesgestao.auth.dto.AparelhoDtos.AparelhoResponse;
import com.cartoesgestao.auth.dto.AparelhoDtos.TokenAparelhoRequest;
import com.cartoesgestao.auth.dto.CadastroRequest;
import com.cartoesgestao.auth.dto.CadastroResponse;
import com.cartoesgestao.auth.dto.TokenRequest;
import com.cartoesgestao.auth.dto.EsqueciSenhaRequest;
import com.cartoesgestao.auth.dto.RedefinirSenhaRequest;
import java.util.List;
import com.cartoesgestao.auth.dto.LoginRequest;
import com.cartoesgestao.auth.dto.SessaoResponse;
import com.cartoesgestao.auth.dto.TrocarSenhaRequest;
import com.cartoesgestao.security.UsuarioAutenticado;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AparelhoService aparelhoService;
    private final RedefinicaoSenhaService redefinicaoSenhaService;
    private final ConfirmacaoEmailService confirmacaoEmailService;

    public AuthController(
            AuthService authService,
            AparelhoService aparelhoService,
            RedefinicaoSenhaService redefinicaoSenhaService,
            ConfirmacaoEmailService confirmacaoEmailService) {
        this.confirmacaoEmailService = confirmacaoEmailService;
        this.authService = authService;
        this.aparelhoService = aparelhoService;
        this.redefinicaoSenhaService = redefinicaoSenhaService;
    }

    /** "Esqueci minha senha" (público): sempre 204, exista ou não a conta. */
    @PostMapping("/esqueci-senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void esqueciSenha(@Valid @RequestBody EsqueciSenhaRequest req) {
        redefinicaoSenhaService.pedir(req.email());
    }

    /** Senha nova a partir do link do e-mail (público; o token vale 30 min, uma vez). */
    @PostMapping("/redefinir-senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void redefinirSenha(@Valid @RequestBody RedefinirSenhaRequest req) {
        redefinicaoSenhaService.redefinir(req.token(), req.novaSenha());
    }

    /** Link do e-mail de confirmação (público; vale 24 h, uma vez): confirma e já entra. */
    @PostMapping("/confirmar-email")
    public SessaoResponse confirmarEmail(@Valid @RequestBody TokenRequest req) {
        return authService.confirmarEmail(req.token());
    }

    /** "Reenviar o link de confirmação" (público): sempre 204, exista ou não a conta. */
    @PostMapping("/reenviar-confirmacao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reenviarConfirmacao(@Valid @RequestBody EsqueciSenhaRequest req) {
        confirmacaoEmailService.reenviar(req.email());
    }

    @PostMapping("/cadastro")
    @ResponseStatus(HttpStatus.CREATED)
    public CadastroResponse cadastrar(@Valid @RequestBody CadastroRequest req) {
        return authService.cadastrar(req);
    }

    @PostMapping("/login")
    public SessaoResponse login(
            @Valid @RequestBody LoginRequest req, @RequestHeader(value = "User-Agent", required = false) String userAgent) {
        return authService.login(req, userAgent);
    }

    /** "Manter conectado": troca o token de aparelho por um token de acesso novo (público). */
    @PostMapping("/aparelho/renovar")
    public SessaoResponse renovarPorAparelho(@Valid @RequestBody TokenAparelhoRequest req) {
        return authService.renovarPorAparelho(req.token());
    }

    /** "Sair" num aparelho conectado: desconecta no servidor (público, idempotente). */
    @PostMapping("/aparelho/sair")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sairDoAparelho(@Valid @RequestBody TokenAparelhoRequest req) {
        aparelhoService.sair(req.token());
    }

    @GetMapping("/aparelhos")
    public List<AparelhoResponse> aparelhos(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return aparelhoService.listar(usuario.id()).stream().map(AparelhoResponse::de).toList();
    }

    @DeleteMapping("/aparelhos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desconectar(@AuthenticationPrincipal UsuarioAutenticado usuario, @PathVariable Integer id) {
        aparelhoService.desconectar(usuario.id(), id);
    }

    @DeleteMapping("/aparelhos")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desconectarTodos(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        aparelhoService.desconectarTodos(usuario.id());
    }

    /** Troca um token ainda válido por um novo (o frontend chama enquanto o usuário usa a tela). */
    @PostMapping("/renovar")
    public SessaoResponse renovar(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return authService.renovar(usuario.id());
    }

    @PostMapping("/trocar-senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void trocarSenha(
            @AuthenticationPrincipal UsuarioAutenticado usuario, @Valid @RequestBody TrocarSenhaRequest req) {
        authService.trocarSenha(usuario.id(), req);
    }
}
