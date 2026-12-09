package com.cartoesgestao.notificacao;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Envio por SMTP (mesmo servidor do Commander - decisão do Romulo, 09/12). Best-effort e
 * assíncrono: falha de envio (SMTP não configurado, fora do ar, credencial errada) só gera um
 * aviso no log. Recebe só tipos simples, nunca entidade JPA (roda fora da transação).
 */
@Service
public class EmailService {

    public record Corpo(String texto, String html) {
    }

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final String host;
    private final String remetente;

    public EmailService(
            JavaMailSender mailSender,
            @Value("${spring.mail.host:}") String host,
            @Value("${notificacao.email-remetente:}") String remetenteConfigurado,
            @Value("${spring.mail.username:}") String username) {
        this.mailSender = mailSender;
        this.host = host;
        this.remetente = remetenteConfigurado.isBlank() ? username : remetenteConfigurado;
    }

    @Async("emailExecutor")
    public void enviar(String destinatario, String assunto, Corpo corpo) {
        if (host == null || host.isBlank()) {
            // Sem o link no log: ele dá acesso à conta.
            log.warn("E-mail não enviado (SMTP não configurado - defina MAIL_HOST/MAIL_USERNAME/MAIL_PASSWORD): assunto={}", assunto);
            return;
        }
        try {
            MimeMessage mensagem = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensagem, true, "UTF-8");
            if (!remetente.isBlank()) helper.setFrom(remetente);
            helper.setTo(destinatario);
            helper.setSubject(assunto);
            helper.setText(corpo.texto(), corpo.html());
            mailSender.send(mensagem);
            log.info("E-mail enviado: assunto={}", assunto);
        } catch (Exception e) {
            log.warn("Falha ao enviar e-mail ({}): {}", assunto, e.getMessage());
        }
    }
}
