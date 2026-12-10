package com.cartoesgestao.assinatura;

import com.cartoesgestao.common.ResourceNotFoundException;
import com.cartoesgestao.security.UsuarioAutenticado;
import com.cartoesgestao.usuario.RegraAcesso;
import com.cartoesgestao.usuario.Usuario;
import com.cartoesgestao.usuario.UsuarioRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tela de renovação do plano anual: prazo atual, preço, Pix (copia e cola + QR) com o código da
 * conta e o WhatsApp da Romtech para mandar o comprovante. Liberado mesmo com o acesso vencido
 * (ver JwtAuthenticationFilter). A liberação é manual: o admin confere o Pix e clica "+1 ano".
 */
@RestController
public class AssinaturaController {

    public record AssinaturaResponse(
            LocalDate acessoAte,
            boolean vencido,
            Long diasRestantes,
            BigDecimal preco,
            /** Identificador da conta no Pix (txid) e na mensagem do WhatsApp. */
            String codigo,
            String pixCopiaECola,
            /** data:image/svg+xml do QR Code. */
            String pixQrCode,
            String recebedor,
            /** Só dígitos, com DDI (para wa.me). */
            String whatsapp) {
    }

    private final UsuarioRepository usuarioRepository;
    private final BigDecimal preco;
    private final String chave;
    private final String nome;
    private final String cidade;
    private final String whatsapp;

    public AssinaturaController(
            UsuarioRepository usuarioRepository,
            @Value("${app.plano.preco}") BigDecimal preco,
            @Value("${app.pix.chave}") String chave,
            @Value("${app.pix.nome}") String nome,
            @Value("${app.pix.cidade}") String cidade,
            @Value("${app.whatsapp}") String whatsapp) {
        this.usuarioRepository = usuarioRepository;
        this.preco = preco;
        this.chave = chave;
        this.nome = nome;
        this.cidade = cidade;
        this.whatsapp = whatsapp;
    }

    /** "MF00012": prefixo do produto + id da conta. */
    public static String codigo(Integer usuarioId) {
        return String.format("MF%05d", usuarioId);
    }

    @GetMapping("/api/assinatura")
    public AssinaturaResponse ver(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        Usuario u = usuarioRepository.findById(usuario.id())
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));
        LocalDate hoje = LocalDate.now();
        String codigo = codigo(u.getId());
        String pix = BrCodePix.gerar(chave, nome, cidade, preco, codigo);
        return new AssinaturaResponse(u.getAcessoAte(), u.acessoVencido(hoje), RegraAcesso.diasRestantes(u.getAcessoAte(), hoje),
                preco, codigo, pix, QrCodeSvg.dataUrl(pix), BrCodePix.limpar(nome, 25), whatsapp.replaceAll("\\D", ""));
    }
}
