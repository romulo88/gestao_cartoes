package com.cartoesgestao.auth;

import com.cartoesgestao.common.InvalidRequestException;
import com.cartoesgestao.compartilhamento.TokenCompartilhamento;
import com.cartoesgestao.notificacao.EmailService;
import com.cartoesgestao.usuario.RegraAcesso;
import com.cartoesgestao.usuario.Usuario;
import com.cartoesgestao.usuario.UsuarioRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

/**
 * Confirmação do e-mail do cadastro (pedido do Romulo, 10/12): a conta nova só entra depois de
 * abrir o link. Mesmo esquema do "Esqueci minha senha": token de 256 bits, banco só com o
 * SHA-256, uso único; vale {@link #VALIDADE_HORAS} h; no máximo {@link #MAX_POR_HORA} e-mails
 * por conta por hora. O pedido de reenvio responde igual exista ou não a conta.
 */
@Service
public class ConfirmacaoEmailService {

    static final int VALIDADE_HORAS = 24;
    static final int MAX_POR_HORA = 3;
    static final String LINK_INVALIDO =
            "Este link não vale mais (expirou ou já foi usado). Entre com seu e-mail e senha para receber outro.";

    private final UsuarioRepository usuarioRepository;
    private final ConfirmacaoEmailRepository repository;
    private final EmailService emailService;
    private final String urlPublica;

    public ConfirmacaoEmailService(
            UsuarioRepository usuarioRepository,
            ConfirmacaoEmailRepository repository,
            EmailService emailService,
            @Value("${app.url-publica}") String urlPublica) {
        this.usuarioRepository = usuarioRepository;
        this.repository = repository;
        this.emailService = emailService;
        this.urlPublica = urlPublica.replaceAll("/+$", "");
    }

    /** Manda o link (se ainda não confirmou e não passou do limite por hora). */
    @Transactional
    public void enviar(Usuario u) {
        if (u.isEmailConfirmado()) return;
        LocalDateTime agora = LocalDateTime.now();
        if (repository.countByUsuarioIdAndCreatedAtAfter(u.getId(), agora.minusHours(1)) >= MAX_POR_HORA) return;

        String token = TokenCompartilhamento.gerar();
        ConfirmacaoEmail c = new ConfirmacaoEmail();
        c.setUsuarioId(u.getId());
        c.setTokenHash(TokenCompartilhamento.hash(token));
        c.setExpiraEm(agora.plusHours(VALIDADE_HORAS));
        repository.save(c);

        // Token depois do "#": não vai para log de servidor nem para o Referer.
        String link = urlPublica + "/confirmar-email#" + token;
        emailService.enviar(u.getEmail(), "Minhas finanças - confirme seu e-mail", corpo(u.getNome(), link));
    }

    /** "Reenviar o link" (público): sempre 204, exista ou não a conta. */
    @Transactional
    public void reenviar(String email) {
        usuarioRepository.findByEmail(email.trim().toLowerCase()).ifPresent(this::enviar);
    }

    /** Link aberto: marca o e-mail como confirmado e devolve a conta (o controller já loga). */
    @Transactional
    public Usuario confirmar(String token) {
        if (!TokenCompartilhamento.formatoValido(token)) throw new InvalidRequestException(LINK_INVALIDO);
        ConfirmacaoEmail c = repository.findByTokenHash(TokenCompartilhamento.hash(token))
                .filter(x -> x.getUsadoEm() == null && x.getExpiraEm().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new InvalidRequestException(LINK_INVALIDO));
        Usuario u = usuarioRepository.findById(c.getUsuarioId()).orElseThrow(() -> new InvalidRequestException(LINK_INVALIDO));
        c.setUsadoEm(LocalDateTime.now());
        repository.saveAndFlush(c);
        marcarConfirmado(u);
        return u;
    }

    /**
     * Confirma (link, senha redefinida pelo e-mail ou o admin à mão). Os 15 dias grátis contam
     * a partir da confirmação: quem demorou a abrir o e-mail não perde dias de teste.
     */
    @Transactional
    public void marcarConfirmado(Usuario u) {
        if (u.isEmailConfirmado()) return;
        u.setEmailConfirmadoEm(LocalDateTime.now());
        LocalDate fimDoTeste = RegraAcesso.fimDoTeste(LocalDate.now());
        if (u.getAcessoAte() != null && u.getAcessoAte().isBefore(fimDoTeste)) u.setAcessoAte(fimDoTeste);
        repository.apagarPendentes(u.getId());
    }

    /** Faxina diária: links com mais de 2 dias já não servem para nada. */
    @Scheduled(cron = "0 45 3 * * *")
    @Transactional
    public void faxina() {
        repository.apagarAntigos(LocalDateTime.now().minusDays(2));
    }

    private static EmailService.Corpo corpo(String nome, String link) {
        String primeiroNome = nome == null ? "" : nome.trim().split("\\s+")[0];
        String texto = """
                Olá, %s!

                Falta só um passo para usar o Minhas finanças: confirme seu e-mail abrindo o link
                abaixo (vale %d horas):

                %s

                Se você não criou uma conta, ignore este e-mail.
                """.formatted(primeiroNome, VALIDADE_HORAS, link);
        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:520px;margin:0 auto;color:#0f172a">
                  <div style="background:linear-gradient(135deg,#0f172a,#1e3a8a);color:#fff;padding:18px 24px;border-radius:12px 12px 0 0;font-size:18px;font-weight:bold">Minhas finanças</div>
                  <div style="border:1px solid #e2e8f0;border-top:0;border-radius:0 0 12px 12px;padding:24px">
                    <p style="margin:0 0 12px">Olá, %s!</p>
                    <p style="margin:0 0 20px">Falta só um passo: confirme seu e-mail para começar a usar. O link vale <b>%d horas</b>.</p>
                    <p style="margin:0 0 24px"><a href="%s" style="background:#0f172a;color:#fff;text-decoration:none;padding:12px 20px;border-radius:8px;display:inline-block;font-weight:bold">Confirmar e-mail</a></p>
                    <p style="margin:0;color:#64748b;font-size:13px">Se você não criou uma conta, ignore este e-mail.</p>
                  </div>
                </div>
                """.formatted(HtmlUtils.htmlEscape(primeiroNome), VALIDADE_HORAS, HtmlUtils.htmlEscape(link));
        return new EmailService.Corpo(texto, html);
    }
}
