package br.gov.lagoaserena.pautas.equipe;

import java.util.List;
import java.util.UUID;

import br.gov.lagoaserena.pautas.equipe.EquipeDtos.Credenciais;
import br.gov.lagoaserena.pautas.equipe.EquipeDtos.EdicaoMembro;
import br.gov.lagoaserena.pautas.equipe.EquipeDtos.Membro;
import br.gov.lagoaserena.pautas.equipe.EquipeDtos.NovoMembro;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/equipe")
@PreAuthorize("hasAnyRole('EDITOR','GESTOR')")
public class EquipeController {

    private final EquipeService service;

    public EquipeController(EquipeService service) {
        this.service = service;
    }

    @GetMapping
    List<Membro> listar(@AuthenticationPrincipal UsuarioAtual u) {
        return service.listar(u);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Credenciais criar(@AuthenticationPrincipal UsuarioAtual u, @Valid @RequestBody NovoMembro novo) {
        return service.criar(u, novo);
    }

    @PutMapping("/{id}")
    Membro editar(@AuthenticationPrincipal UsuarioAtual u, @PathVariable UUID id, @Valid @RequestBody EdicaoMembro edicao) {
        return service.editar(u, id, edicao);
    }

    @PostMapping("/{id}/senha-provisoria")
    Credenciais novaSenha(@AuthenticationPrincipal UsuarioAtual u, @PathVariable UUID id) {
        return service.novaSenhaProvisoria(u, id);
    }

    @PostMapping("/{id}/desativacao")
    Membro desativar(@AuthenticationPrincipal UsuarioAtual u, @PathVariable UUID id) {
        return service.desativar(u, id);
    }

    @PostMapping("/{id}/reativacao")
    Credenciais reativar(@AuthenticationPrincipal UsuarioAtual u, @PathVariable UUID id) {
        return service.reativar(u, id);
    }
}
