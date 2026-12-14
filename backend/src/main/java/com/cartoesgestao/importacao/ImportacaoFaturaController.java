package com.cartoesgestao.importacao;

import com.cartoesgestao.importacao.dto.PreviaImportacao;
import com.cartoesgestao.security.UsuarioAutenticado;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/cartoes")
public class ImportacaoFaturaController {

    private final ImportacaoFaturaService service;
    private final LeitorFaturaIa leitor;

    public ImportacaoFaturaController(ImportacaoFaturaService service, LeitorFaturaIa leitor) {
        this.service = service;
        this.leitor = leitor;
    }

    /** A tela só mostra "Importar fatura" se o servidor tiver a chave da API. */
    @GetMapping("/importar-fatura/disponivel")
    public java.util.Map<String, Boolean> disponivel() {
        return java.util.Map.of("disponivel", leitor.disponivel());
    }

    /** Lê o PDF e devolve a prévia (não grava nada). */
    @PostMapping(value = "/{id}/importar-fatura", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PreviaImportacao ler(
            @AuthenticationPrincipal UsuarioAutenticado u, @PathVariable Integer id, @RequestParam("arquivo") MultipartFile arquivo,
            @RequestParam(value = "senha", required = false) String senha) {
        return service.ler(u.id(), id, arquivo, senha);
    }
}
