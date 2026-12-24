package com.cartoesgestao.admin;

import com.cartoesgestao.admin.AdminService.UsuarioAdminResponse;
import com.cartoesgestao.security.UsuarioAutenticado;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Menu Administração. Toda rota confere {@code usuarios.admin} no banco (403 para os demais). */
@RestController
@RequestMapping("/api/admin/usuarios")
public class AdminController {

    public record AcessoRequest(LocalDate acessoAte) {
    }

    public record AcessoResponse(LocalDate acessoAte) {
    }

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public List<UsuarioAdminResponse> listar(@AuthenticationPrincipal UsuarioAutenticado admin) {
        adminService.exigirAdmin(admin.id());
        return adminService.listar();
    }

    /** {"acessoAte": "2027-12-09"} ou {"acessoAte": null} (sem prazo). */
    @PutMapping("/{id}/acesso")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void definirAcesso(
            @AuthenticationPrincipal UsuarioAutenticado admin, @PathVariable Integer id, @RequestBody AcessoRequest req) {
        adminService.exigirAdmin(admin.id());
        adminService.definirAcesso(id, req.acessoAte());
    }

    @PostMapping("/{id}/mais-um-ano")
    public AcessoResponse maisUmAno(@AuthenticationPrincipal UsuarioAutenticado admin, @PathVariable Integer id) {
        adminService.exigirAdmin(admin.id());
        return new AcessoResponse(adminService.maisUmAno(id));
    }

    @PostMapping("/{id}/confirmar-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmarEmail(@AuthenticationPrincipal UsuarioAutenticado admin, @PathVariable Integer id) {
        adminService.exigirAdmin(admin.id());
        adminService.confirmarEmail(id);
    }

    @PostMapping("/{id}/reenviar-confirmacao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reenviarConfirmacao(@AuthenticationPrincipal UsuarioAutenticado admin, @PathVariable Integer id) {
        adminService.exigirAdmin(admin.id());
        adminService.reenviarConfirmacao(id);
    }

    @PostMapping("/{id}/bloquear")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void bloquear(@AuthenticationPrincipal UsuarioAutenticado admin, @PathVariable Integer id) {
        adminService.exigirAdmin(admin.id());
        adminService.bloquear(admin.id(), id);
    }

    @PostMapping("/{id}/desbloquear")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desbloquear(@AuthenticationPrincipal UsuarioAutenticado admin, @PathVariable Integer id) {
        adminService.exigirAdmin(admin.id());
        adminService.desbloquear(id);
    }

    /** {"email": "..."} da conta, como confirmação. POST com corpo (e não DELETE com ?email=)
     * para o e-mail não aparecer em log de URL. */
    @PostMapping("/{id}/excluir")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(
            @AuthenticationPrincipal UsuarioAutenticado admin, @PathVariable Integer id, @RequestBody ExcluirRequest req) {
        adminService.exigirAdmin(admin.id());
        adminService.excluir(admin.id(), id, req.email());
    }

    /** Apaga tudo o que a pessoa cadastrou; a conta e o prazo ficam. {"email": "..."} confirma. */
    @PostMapping("/{id}/zerar-dados")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void zerarDados(
            @AuthenticationPrincipal UsuarioAutenticado admin, @PathVariable Integer id, @RequestBody ExcluirRequest req) {
        adminService.exigirAdmin(admin.id());
        adminService.zerarDados(admin.id(), id, req.email());
    }

    public record ExcluirRequest(String email) {
    }
}
