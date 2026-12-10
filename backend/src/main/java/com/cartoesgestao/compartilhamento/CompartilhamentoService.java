package com.cartoesgestao.compartilhamento;

import com.cartoesgestao.common.InvalidRequestException;
import com.cartoesgestao.common.ResourceNotFoundException;
import com.cartoesgestao.compartilhamento.dto.CompartilhamentoDtos.CompartilhamentoResponse;
import com.cartoesgestao.compartilhamento.dto.CompartilhamentoDtos.CriadoResponse;
import com.cartoesgestao.usuario.RegraAcesso;
import com.cartoesgestao.usuario.UsuarioRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompartilhamentoService {

    /** Um link só (decisão do Romulo): pode ser passado a quem ele quiser; se vazar, revoga e
     * cria outro. Quem já tinha mais fica com eles até revogar. */
    static final int MAX_POR_USUARIO = 1;

    private final CompartilhamentoRepository repository;
    private final UsuarioRepository usuarioRepository;

    public CompartilhamentoService(CompartilhamentoRepository repository, UsuarioRepository usuarioRepository) {
        this.repository = repository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional(readOnly = true)
    public List<CompartilhamentoResponse> listar(Integer usuarioId) {
        return repository.findByUsuarioIdOrderByCreatedAtDesc(usuarioId).stream()
                .map(CompartilhamentoResponse::de)
                .toList();
    }

    @Transactional
    public CriadoResponse criar(Integer usuarioId, String nome) {
        if (repository.countByUsuarioId(usuarioId) >= MAX_POR_USUARIO) {
            throw new InvalidRequestException("Você já tem um link. Revogue o atual antes de criar outro.");
        }
        String token = TokenCompartilhamento.gerar();
        Compartilhamento c = new Compartilhamento();
        c.setUsuarioId(usuarioId);
        c.setNome(nome.trim());
        c.setTokenHash(TokenCompartilhamento.hash(token));
        repository.saveAndFlush(c);
        return new CriadoResponse(CompartilhamentoResponse.de(c), token);
    }

    /** Revogar = apagar: o link para de funcionar na hora. */
    @Transactional
    public void revogar(Integer usuarioId, Integer id) {
        repository.delete(repository.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Link não encontrado")));
    }

    /**
     * Dono do link (id do usuário). Token inválido, malformado ou revogado = 404, sem dizer
     * qual dos casos. Atualiza o "último acesso" no máximo a cada 5 minutos (cada abertura do
     * painel faz várias chamadas).
     */
    @Transactional
    public Integer resolver(String token) {
        if (!TokenCompartilhamento.formatoValido(token)) throw linkInvalido();
        Compartilhamento c = repository.findByTokenHash(TokenCompartilhamento.hash(token)).orElseThrow(this::linkInvalido);
        // Dono bloqueado ou com o plano vencido: o link para de funcionar junto (volta sozinho
        // quando o acesso for liberado).
        var dono = usuarioRepository.situacao(c.getUsuarioId()).orElseThrow(this::linkInvalido);
        if (dono.bloqueadoEm() != null || RegraAcesso.vencido(dono.acessoAte(), LocalDate.now())) throw linkInvalido();
        LocalDateTime agora = LocalDateTime.now();
        if (c.getUltimoAcesso() == null || c.getUltimoAcesso().isBefore(agora.minusMinutes(5))) {
            c.setUltimoAcesso(agora);
        }
        return c.getUsuarioId();
    }

    private ResourceNotFoundException linkInvalido() {
        return new ResourceNotFoundException("Link inválido ou revogado. Peça um novo a quem compartilhou.");
    }
}
