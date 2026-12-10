package com.cartoesgestao.auth;

import com.cartoesgestao.common.InvalidRequestException;
import com.cartoesgestao.compartilhamento.TokenCompartilhamento;
import com.cartoesgestao.notificacao.EmailService;
import com.cartoesgestao.usuario.Usuario;
import com.cartoesgestao.usuario.UsuarioRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

/**
 * "Esqueci minha senha" (pedido do Romulo, 09/12): link por e-mail, 30 min, uso único. O pedido
 * responde igual exista ou não a conta (não revela quem tem cadastro); no máximo
 * {@link #MAX_POR_HORA} links por conta por hora. Redefinir desconecta todos os aparelhos
 * ("Manter conectado") e invalida os outros links pendentes.
 */
@Service
public class RedefinicaoSenhaService {

    static final int VALIDADE_MINUTOS = 30;
    static final int MAX_POR_HORA = 3;
    static final String LINK_INVALIDO = "Este link não vale mais (expirou ou já foi usado). Peça um novo em \"Esqueci minha senha\".";

    private final UsuarioRepository usuarioRepository;
    private final RedefinicaoSenhaRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final AparelhoService aparelhoService;
    private final EmailService emailService;
    private final ConfirmacaoEmailService confirmacaoEmailService;
    private final String urlPublica;

    public RedefinicaoSenhaService(
            UsuarioRepository usuarioRepository,
            RedefinicaoSenhaRepository repository,
            PasswordEncoder passwordEncoder,
            AparelhoService aparelhoService,
            EmailService emailService,
            ConfirmacaoEmailService confirmacaoEmailService,
            @Value("${app.url-publica}") String urlPublica) {
        this.usuarioRepository = usuarioRepository;
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.aparelhoService = aparelhoService;
        this.emailService = emailService;
        this.confirmacaoEmailService = confirmacaoEmailService;
        this.urlPublica = urlPublica.replaceAll("/+$", "");
    }

    @Transactional
    public void pedir(String email) {
        Optional<Usuario> achado = usuarioRepository.findByEmail(email.trim().toLowerCase());
        if (achado.isEmpty()) return;
        Usuario u = achado.get();
        LocalDateTime agora = LocalDateTime.now();
        if (repository.countByUsuarioIdAndCreatedAtAfter(u.getId(), agora.minusHours(1)) >= MAX_POR_HORA) return;

        String token = TokenCompartilhamento.gerar();
        RedefinicaoSenha r = new RedefinicaoSenha();
        r.setUsuarioId(u.getId());
        r.setTokenHash(TokenCompartilhamento.hash(token));
        r.setExpiraEm(agora.plusMinutes(VALIDADE_MINUTOS));
        repository.save(r);

        // Token depois do "#": não vai para log de servidor nem para o Referer.
        String link = urlPublica + "/redefinir-senha#" + token;
        emailService.enviar(u.getEmail(), "Minhas finanças - criar uma senha nova", corpo(u.getNome(), link));
    }

    @Transactional
    public void redefinir(String token, String novaSenha) {
        if (!TokenCompartilhamento.formatoValido(token)) throw new InvalidRequestException(LINK_INVALIDO);
        RedefinicaoSenha r = repository.findByTokenHash(TokenCompartilhamento.hash(token))
                .filter(x -> x.getUsadoEm() == null && x.getExpiraEm().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new InvalidRequestException(LINK_INVALIDO));
        Usuario u = usuarioRepository.findById(r.getUsuarioId()).orElseThrow(() -> new InvalidRequestException(LINK_INVALIDO));
        u.setSenhaHash(passwordEncoder.encode(novaSenha));
        r.setUsadoEm(LocalDateTime.now());
        repository.saveAndFlush(r);
        repository.apagarPendentes(u.getId());
        // Abriu um link mandado para o e-mail: o e-mail é dele (vale como confirmação).
        confirmacaoEmailService.marcarConfirmado(u);
        aparelhoService.desconectarTodos(u.getId());
    }

    /** Faxina diária: pedidos com mais de 1 dia já não servem para nada. */
    @Scheduled(cron = "0 40 3 * * *")
    @Transactional
    public void faxina() {
        repository.apagarAntigos(LocalDateTime.now().minusDays(1));
    }

    private static EmailService.Corpo corpo(String nome, String link) {
        String primeiroNome = nome == null ? "" : nome.trim().split("\s+")[0];
        String texto = """
                Olá, %s!

                Recebemos um pedido para criar uma senha nova no Minhas finanças.
                Abra o link abaixo (vale %d minutos e funciona uma vez só):

                %s

                Se não foi você, ignore este e-mail: sua senha continua a mesma.
                """.formatted(primeiroNome, VALIDADE_MINUTOS, link);
        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:520px;margin:0 auto;color:#0f172a">
                  <div style="background:linear-gradient(135deg,#0f172a,#1e3a8a);color:#fff;padding:18px 24px;border-radius:12px 12px 0 0;font-size:18px;font-weight:bold">Minhas finanças</div>
                  <div style="border:1px solid #e2e8f0;border-top:0;border-radius:0 0 12px 12px;padding:24px">
                    <p style="margin:0 0 12px">Olá, %s!</p>
                    <p style="margin:0 0 20px">Recebemos um pedido para criar uma senha nova. Clique no botão abaixo - o link vale <b>%d minutos</b> e funciona uma vez só.</p>
                    <p style="margin:0 0 24px"><a href="%s" style="background:#0f172a;color:#fff;text-decoration:none;padding:12px 20px;border-radius:8px;display:inline-block;font-weight:bold">Criar senha nova</a></p>
                    <p style="margin:0;color:#64748b;font-size:13px">Se não foi você, ignore este e-mail: sua senha continua a mesma.</p>
                  </div>
                </div>
                """.formatted(HtmlUtils.htmlEscape(primeiroNome), VALIDADE_MINUTOS, HtmlUtils.htmlEscape(link));
        return new EmailService.Corpo(texto, html);
    }
}
