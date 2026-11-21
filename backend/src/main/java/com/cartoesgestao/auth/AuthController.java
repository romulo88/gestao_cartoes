package com.cartoesgestao.auth;

import com.cartoesgestao.auth.dto.AparelhoDtos.AparelhoResponse;
import com.cartoesgestao.auth.dto.AparelhoDtos.TokenAparelhoRequest;
import com.cartoesgestao.auth.dto.CadastroRequest;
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

    public AuthController(AuthService authService, AparelhoService aparelhoService) {
        this.authService = authService;
        this.aparelhoService = aparelhoService;
    }

    @PostMapping("/cadastro")
    @ResponseStatus(HttpStatus.CREATED)
    public SessaoResponse cadastrar(@Valid @RequestBody CadastroRequest req) {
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
