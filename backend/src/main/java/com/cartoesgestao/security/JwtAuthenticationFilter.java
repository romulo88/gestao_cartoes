package com.cartoesgestao.security;

import com.cartoesgestao.common.ErrorResponse;
import com.cartoesgestao.common.UnauthorizedException;
import com.cartoesgestao.usuario.RegraAcesso;
import com.cartoesgestao.usuario.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Lê {@code Authorization: Bearer <token>} e autentica a requisição com um
 * {@link UsuarioAutenticado}. Token ausente ou inválido = segue sem autenticação, e o
 * Spring Security devolve 401 nos endpoints protegidos.
 *
 * <p>Com token válido, confere também a conta no banco (uma consulta pela chave), para que
 * bloqueio e prazo valham NA HORA, sem esperar o token vencer:
 * <ul>
 *   <li>conta apagada ou bloqueada → como sem token (401);
 *   <li>acesso vencido → 402 em tudo, menos {@code /api/auth/**} (renovar, sair) e
 *       {@code /api/assinatura} (tela de pagamento). Quando o admin estende o prazo, a próxima
 *       requisição já passa.
 * </ul> */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String ACESSO_VENCIDO = "Seu acesso venceu. Renove o plano para continuar.";

    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(JwtService jwtService, UsuarioRepository usuarioRepository, ObjectMapper objectMapper) {
        this.jwtService = jwtService;
        this.usuarioRepository = usuarioRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return path.equals("/api/auth/login")
                || path.equals("/api/auth/cadastro")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            try {
                UsuarioAutenticado usuario = jwtService.validar(header.substring(7));
                var situacao = usuarioRepository.situacao(usuario.id()).orElse(null);
                if (situacao == null || situacao.bloqueadoEm() != null) {
                    SecurityContextHolder.clearContext();
                } else if (RegraAcesso.vencido(situacao.acessoAte(), LocalDate.now()) && !liberadoComAcessoVencido(request)) {
                    responderAcessoVencido(response);
                    return;
                } else {
                    var authentication = new UsernamePasswordAuthenticationToken(usuario, null, List.of());
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (UnauthorizedException ex) {
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }

    private static boolean liberadoComAcessoVencido(HttpServletRequest request) {
        String path = request.getServletPath();
        return path.startsWith("/api/auth/") || path.equals("/api/assinatura");
    }

    private void responderAcessoVencido(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_PAYMENT_REQUIRED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), ErrorResponse.of(402, "Payment Required", ACESSO_VENCIDO));
    }
}
