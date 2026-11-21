package com.cartoesgestao.movimento;

import com.cartoesgestao.movimento.dto.MovimentoDtos.MovimentoRequest;
import com.cartoesgestao.movimento.dto.MovimentoDtos.MovimentoResponse;
import com.cartoesgestao.movimento.dto.MovimentoDtos.PagarRequest;
import com.cartoesgestao.movimento.dto.MovimentoDtos.RecorrenteRequest;
import com.cartoesgestao.movimento.dto.MovimentoDtos.RecorrenteResponse;
import com.cartoesgestao.security.UsuarioAutenticado;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Receitas e despesas de conta (a lista do mês vem em /api/orcamento) e contas fixas. */
@RestController
@RequestMapping("/api")
public class MovimentoController {

    private final MovimentoService service;

    public MovimentoController(MovimentoService service) {
        this.service = service;
    }

    @PostMapping("/movimentos")
    @ResponseStatus(HttpStatus.CREATED)
    public MovimentoResponse criar(@AuthenticationPrincipal UsuarioAutenticado u, @Valid @RequestBody MovimentoRequest req) {
        return service.criar(u.id(), req);
    }

    @PutMapping("/movimentos/{id}")
    public MovimentoResponse atualizar(
            @AuthenticationPrincipal UsuarioAutenticado u, @PathVariable Integer id, @Valid @RequestBody MovimentoRequest req) {
        return service.atualizar(u.id(), id, req);
    }

    @DeleteMapping("/movimentos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@AuthenticationPrincipal UsuarioAutenticado u, @PathVariable Integer id) {
        service.excluir(u.id(), id);
    }

    @PostMapping("/movimentos/{id}/pagamento")
    public MovimentoResponse pagar(
            @AuthenticationPrincipal UsuarioAutenticado u, @PathVariable Integer id, @Valid @RequestBody PagarRequest req) {
        return service.pagar(u.id(), id, req);
    }

    @DeleteMapping("/movimentos/{id}/pagamento")
    public MovimentoResponse desfazerPagamento(@AuthenticationPrincipal UsuarioAutenticado u, @PathVariable Integer id) {
        return service.desfazerPagamento(u.id(), id);
    }

    @GetMapping("/contas-fixas")
    public List<RecorrenteResponse> listarRecorrentes(@AuthenticationPrincipal UsuarioAutenticado u) {
        return service.listarRecorrentes(u.id());
    }

    @PostMapping("/contas-fixas")
    @ResponseStatus(HttpStatus.CREATED)
    public RecorrenteResponse criarRecorrente(
            @AuthenticationPrincipal UsuarioAutenticado u, @Valid @RequestBody RecorrenteRequest req) {
        return service.criarRecorrente(u.id(), req);
    }

    @PutMapping("/contas-fixas/{id}")
    public RecorrenteResponse atualizarRecorrente(
            @AuthenticationPrincipal UsuarioAutenticado u, @PathVariable Integer id, @Valid @RequestBody RecorrenteRequest req) {
        return service.atualizarRecorrente(u.id(), id, req);
    }

    @DeleteMapping("/contas-fixas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluirRecorrente(@AuthenticationPrincipal UsuarioAutenticado u, @PathVariable Integer id) {
        service.excluirRecorrente(u.id(), id);
    }
}
