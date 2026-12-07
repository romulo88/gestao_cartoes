package com.cartoesgestao.orcamento;

import com.cartoesgestao.orcamento.dto.OrcamentoDtos.OrcamentoResponse;
import com.cartoesgestao.orcamento.dto.OrcamentoDtos.PagarFaturaRequest;
import com.cartoesgestao.orcamento.dto.OrcamentoDtos.PainelOrcamento;
import com.cartoesgestao.security.UsuarioAutenticado;
import jakarta.validation.Valid;
import java.time.YearMonth;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orcamento")
public class OrcamentoController {

    private final OrcamentoService service;

    public OrcamentoController(OrcamentoService service) {
        this.service = service;
    }

    /** Tela do mês ({@code mes}=2026-12; sem ele, o mês de hoje). */
    @GetMapping
    public OrcamentoResponse doMes(
            @AuthenticationPrincipal UsuarioAutenticado u,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        return service.doMes(u.id(), mes != null ? mes : YearMonth.now());
    }

    /** Cards do painel (despesas mensais e "Já devo em"): mês de hoje e o seguinte. */
    @GetMapping("/painel")
    public PainelOrcamento painel(@AuthenticationPrincipal UsuarioAutenticado u) {
        return service.painel(u.id());
    }

    @PostMapping("/faturas/{cartaoId}/{mes}/pagamento")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void pagarFatura(
            @AuthenticationPrincipal UsuarioAutenticado u,
            @PathVariable Integer cartaoId,
            @PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes,
            @Valid @RequestBody PagarFaturaRequest req) {
        service.pagarFatura(u.id(), cartaoId, mes, req);
    }

    @DeleteMapping("/faturas/{cartaoId}/{mes}/pagamento")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desfazerPagamentoFatura(
            @AuthenticationPrincipal UsuarioAutenticado u,
            @PathVariable Integer cartaoId,
            @PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        service.desfazerPagamentoFatura(u.id(), cartaoId, mes);
    }
}
