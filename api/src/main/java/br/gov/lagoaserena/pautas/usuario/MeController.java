package br.gov.lagoaserena.pautas.usuario;

import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.equipe.EquipeDtos.NovaSenha;
import br.gov.lagoaserena.pautas.equipe.EquipeService;
import br.gov.lagoaserena.pautas.pauta.dto.Respostas.Secretaria;
import br.gov.lagoaserena.pautas.secretaria.SecretariaRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class MeController {

    /**
     * @param senhaProvisoria entrou com a senha que a Secom gerou e precisa criar a própria
     * @param demonstracao    persona do modo demonstração (a senha dela é fixa)
     */
    public record Me(UUID id, String nome, String email, Papel papel, String cargo, Secretaria secretaria,
                     boolean senhaProvisoria, boolean demonstracao) {
    }

    private final PerfilRepository perfis;
    private final SecretariaRepository secretarias;
    private final EquipeService equipe;

    public MeController(PerfilRepository perfis, SecretariaRepository secretarias, EquipeService equipe) {
        this.perfis = perfis;
        this.secretarias = secretarias;
        this.equipe = equipe;
    }

    @GetMapping
    Me eu(@AuthenticationPrincipal UsuarioAtual u) {
        Perfil p = perfis.buscarAtivo(u.id()).orElseThrow();
        return new Me(p.id(), p.nome(), p.email(), p.papel(), p.cargo(),
                p.secretariaId() == null ? null : secretarias.buscar(p.secretariaId()),
                equipe.senhaProvisoria(p.id()), equipe.pessoaDaDemonstracao(p.email()));
    }

    @PostMapping("/senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void trocarSenha(@AuthenticationPrincipal UsuarioAtual u, @Valid @RequestBody NovaSenha nova) {
        equipe.trocarPropriaSenha(u, nova.senha());
    }
}
