package com.cartoesgestao.lancamento;

import com.cartoesgestao.common.PaginaResponse;
import com.cartoesgestao.lancamento.LancamentoResponse.TipoLancamento;
import com.cartoesgestao.security.UsuarioAutenticado;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/lancamentos")
public class LancamentoController {

    private final LancamentoService service;

    public LancamentoController(LancamentoService service) {
        this.service = service;
    }

    @GetMapping
    public PaginaResponse<LancamentoResponse> listar(
            @AuthenticationPrincipal UsuarioAutenticado u,
            @RequestParam(required = false) TipoLancamento tipo,
            @RequestParam(required = false) Integer cartaoId,
            @RequestParam(required = false) Integer categoriaId,
            @RequestParam(required = false) String busca,
            @RequestParam(defaultValue = "false") boolean emAberto,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(defaultValue = "0") int pagina) {
        return service.listar(u.id(), tipo, cartaoId, categoriaId, busca, emAberto, de, ate, pagina);
    }
}
