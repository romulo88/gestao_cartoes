package com.cartoesgestao.conta;

import com.cartoesgestao.conta.dto.ContaDtos.AjusteRequest;
import com.cartoesgestao.conta.dto.ContaDtos.ContaRequest;
import com.cartoesgestao.conta.dto.ContaDtos.ContaResponse;
import com.cartoesgestao.conta.dto.ContaDtos.ExtratoResponse;
import com.cartoesgestao.conta.dto.ContaDtos.TransferenciaRequest;
import com.cartoesgestao.security.UsuarioAutenticado;
import jakarta.validation.Valid;
import java.time.YearMonth;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ContaController {

    private final ContaService service;

    public ContaController(ContaService service) {
        this.service = service;
    }

    /** Contas com o saldo de hoje. */
    @GetMapping("/contas")
    public List<ContaResponse> listar(@AuthenticationPrincipal UsuarioAutenticado u) {
        return service.listar(u.id());
    }

    @PostMapping("/contas")
    @ResponseStatus(HttpStatus.CREATED)
    public ContaResponse criar(@AuthenticationPrincipal UsuarioAutenticado u, @Valid @RequestBody ContaRequest req) {
        return service.criar(u.id(), req);
    }

    @PutMapping("/contas/{id}")
    public ContaResponse atualizar(
            @AuthenticationPrincipal UsuarioAutenticado u, @PathVariable Integer id, @Valid @RequestBody ContaRequest req) {
        return service.atualizar(u.id(), id, req);
    }

    @DeleteMapping("/contas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@AuthenticationPrincipal UsuarioAutenticado u, @PathVariable Integer id) {
        service.excluir(u.id(), id);
    }

    /** Extrato do mês ({@code mes}=2026-12; sem ele, o mês de hoje). */
    @GetMapping("/contas/{id}/extrato")
    public ExtratoResponse extrato(
            @AuthenticationPrincipal UsuarioAutenticado u,
            @PathVariable Integer id,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        return service.extrato(u.id(), id, mes != null ? mes : YearMonth.now());
    }

    @PostMapping("/contas/{id}/ajustes")
    @ResponseStatus(HttpStatus.CREATED)
    public void ajustar(
            @AuthenticationPrincipal UsuarioAutenticado u, @PathVariable Integer id, @Valid @RequestBody AjusteRequest req) {
        service.ajustar(u.id(), id, req);
    }

    @DeleteMapping("/ajustes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluirAjuste(@AuthenticationPrincipal UsuarioAutenticado u, @PathVariable Integer id) {
        service.excluirAjuste(u.id(), id);
    }

    @PostMapping("/transferencias")
    @ResponseStatus(HttpStatus.CREATED)
    public void transferir(@AuthenticationPrincipal UsuarioAutenticado u, @Valid @RequestBody TransferenciaRequest req) {
        service.transferir(u.id(), req);
    }

    @DeleteMapping("/transferencias/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluirTransferencia(@AuthenticationPrincipal UsuarioAutenticado u, @PathVariable Integer id) {
        service.excluirTransferencia(u.id(), id);
    }
}
