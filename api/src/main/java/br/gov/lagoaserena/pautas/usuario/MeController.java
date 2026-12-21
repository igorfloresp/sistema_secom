package br.gov.lagoaserena.pautas.usuario;

import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.pauta.dto.Respostas.Secretaria;
import br.gov.lagoaserena.pautas.secretaria.SecretariaRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@RestController
@RequestMapping("/api/me")
public class MeController {

    public record Me(UUID id, String nome, String email, Papel papel, String cargo, Secretaria secretaria) {
    }

    private final PerfilRepository perfis;
    private final SecretariaRepository secretarias;

    public MeController(PerfilRepository perfis, SecretariaRepository secretarias) {
        this.perfis = perfis;
        this.secretarias = secretarias;
    }

    @GetMapping
    Me eu(@AuthenticationPrincipal UsuarioAtual u) {
        Perfil p = perfis.buscarAtivo(u.id()).orElseThrow();
        return new Me(p.id(), p.nome(), p.email(), p.papel(), p.cargo(),
                p.secretariaId() == null ? null : secretarias.buscar(p.secretariaId()));
    }
}
