package com.cartoesgestao.dashboard;

import com.cartoesgestao.dashboard.dto.DashboardResponse;
import com.cartoesgestao.fatura.FaturaService;
import com.cartoesgestao.security.UsuarioAutenticado;
import java.time.YearMonth;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService service;
    private final FaturaService faturaService;
    private final AtividadeService atividadeService;

    public DashboardController(DashboardService service, FaturaService faturaService, AtividadeService atividadeService) {
        this.service = service;
        this.faturaService = faturaService;
        this.atividadeService = atividadeService;
    }

    /** O que aconteceu nos últimos {@code dias} dias (padrão 7, de 1 a 31): compras,
     * receitas/despesas pagas, faturas pagas e transferências, mais recentes primeiro. */
    @GetMapping("/recentes")
    public java.util.List<com.cartoesgestao.dashboard.dto.AtividadeResponse> recentes(
            @AuthenticationPrincipal UsuarioAutenticado u, @RequestParam(defaultValue = "7") int dias) {
        return atividadeService.recentes(u.id(), Math.max(1, Math.min(dias, 31)));
    }

    @GetMapping
    public DashboardResponse doMes(
            @AuthenticationPrincipal UsuarioAutenticado u, @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        return service.doMes(u.id(), mes != null ? mes : faturaService.atual(u.id()));
    }
}
