package com.cartoesgestao.auth;

import com.cartoesgestao.common.ResourceNotFoundException;
import com.cartoesgestao.common.UnauthorizedException;
import com.cartoesgestao.compartilhamento.TokenCompartilhamento;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Manter conectado": token de APARELHO de 30 dias (janela deslizante desde o último uso)
 * que só serve para pedir um token de acesso novo - o de acesso continua de 15 min. Mesmo
 * gerador/hash dos links de compartilhamento (256 bits aleatórios, banco só com SHA-256).
 */
@Service
public class AparelhoService {

    static final int DIAS_CONECTADO = 30;
    static final int MAX_POR_USUARIO = 20;

    private static final Logger log = LoggerFactory.getLogger(AparelhoService.class);

    public record Conectado(AparelhoConectado aparelho, String token) {
    }

    private final AparelhoConectadoRepository repository;

    public AparelhoService(AparelhoConectadoRepository repository) {
        this.repository = repository;
    }

    /** Novo aparelho no login. Passando do limite, o usado há mais tempo é desconectado. */
    @Transactional
    public Conectado conectar(Integer usuarioId, String userAgent) {
        List<AparelhoConectado> existentes = repository.findByUsuarioIdOrderByUltimoUsoDesc(usuarioId);
        for (int i = MAX_POR_USUARIO - 1; i < existentes.size(); i++) repository.delete(existentes.get(i));

        String token = TokenCompartilhamento.gerar();
        LocalDateTime agora = LocalDateTime.now();
        AparelhoConectado a = new AparelhoConectado();
        a.setUsuarioId(usuarioId);
        a.setTokenHash(TokenCompartilhamento.hash(token));
        a.setDescricao(RegraAparelho.descrever(userAgent));
        a.setUltimoUso(agora);
        a.setExpiraEm(agora.plusDays(DIAS_CONECTADO));
        repository.save(a);
        return new Conectado(a, token);
    }

    /** Valida o token de aparelho e empurra a validade para 30 dias a partir de agora. Token
     * desconhecido, malformado ou vencido = 401 (o frontend manda para o login). */
    // noRollbackFor: o 401 de token vencido não pode desfazer o delete do aparelho vencido.
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AparelhoConectado usar(String token) {
        if (!TokenCompartilhamento.formatoValido(token)) throw invalido();
        AparelhoConectado a = repository.findByTokenHash(TokenCompartilhamento.hash(token)).orElseThrow(this::invalido);
        LocalDateTime agora = LocalDateTime.now();
        if (a.getExpiraEm().isBefore(agora)) {
            repository.delete(a);
            throw invalido();
        }
        a.setUltimoUso(agora);
        a.setExpiraEm(agora.plusDays(DIAS_CONECTADO));
        return a;
    }

    /** "Sair" num aparelho conectado: apaga no servidor. Idempotente (token já apagado = ok). */
    @Transactional
    public void sair(String token) {
        if (!TokenCompartilhamento.formatoValido(token)) return;
        repository.findByTokenHash(TokenCompartilhamento.hash(token)).ifPresent(repository::delete);
    }

    @Transactional(readOnly = true)
    public List<AparelhoConectado> listar(Integer usuarioId) {
        return repository.findByUsuarioIdOrderByUltimoUsoDesc(usuarioId);
    }

    @Transactional
    public void desconectar(Integer usuarioId, Integer id) {
        repository.delete(repository.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Aparelho não encontrado")));
    }

    @Transactional
    public int desconectarTodos(Integer usuarioId) {
        return repository.apagarDoUsuario(usuarioId);
    }

    /** Faxina diária dos vencidos (os usados já se apagam sozinhos ao vencer). */
    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void apagarVencidos() {
        int n = repository.apagarVencidos(LocalDateTime.now());
        if (n > 0) log.info("{} aparelho(s) conectado(s) vencido(s) apagado(s)", n);
    }

    private UnauthorizedException invalido() {
        return new UnauthorizedException("Este aparelho foi desconectado. Entre de novo.");
    }
}
