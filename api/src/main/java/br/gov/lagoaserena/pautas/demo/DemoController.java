package br.gov.lagoaserena.pautas.demo;

import java.util.List;

import br.gov.lagoaserena.pautas.usuario.SupabaseAuthCliente;
import br.gov.lagoaserena.pautas.config.AppProperties;
import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.dominio.RegraNegocioException;
import br.gov.lagoaserena.pautas.erro.NaoEncontradoException;
import br.gov.lagoaserena.pautas.secretaria.SecretariaRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;

/**
 * Modo demonstração: login com um clique nas personas do case. A senha fica só no
 * servidor; o navegador recebe uma sessão normal do Supabase. Desligado por padrão.
 */
@RestController
@RequestMapping("/api/demo")
public class DemoController {

    private static final Logger log = LoggerFactory.getLogger(DemoController.class);

    public record Persona(String chave, String nome, String titulo, String descricao, Papel papel, String secretaria) {
    }

    public record Personas(boolean habilitado, List<Persona> personas) {
    }

    public record PedidoSessao(@NotBlank @Size(max = 40) String persona) {
    }

    private final AppProperties props;
    private final SupabaseAuthCliente auth;
    private final SecretariaRepository secretarias;
    private final InicializadorDemo inicializador;

    public DemoController(AppProperties props, SupabaseAuthCliente auth, SecretariaRepository secretarias,
                          InicializadorDemo inicializador) {
        this.props = props;
        this.auth = auth;
        this.secretarias = secretarias;
        this.inicializador = inicializador;
    }

    @GetMapping("/personas")
    Personas personas() {
        if (!props.demo().enabled()) {
            return new Personas(false, List.of());
        }
        List<Persona> lista = CatalogoDemo.USUARIOS.stream()
                .filter(u -> u.persona() != null)
                .map(u -> new Persona(u.chave(), u.nome(), u.persona(), u.descricaoPersona(), u.papel(),
                        u.secretariaId() == null ? null : secretarias.buscar(u.secretariaId()).sigla()))
                .toList();
        return new Personas(true, lista);
    }

    @PostMapping("/sessao")
    SupabaseAuthCliente.Sessao sessao(@Valid @RequestBody PedidoSessao pedido) {
        if (!props.demo().enabled()) {
            throw new NaoEncontradoException("Modo demonstração desligado.");
        }
        if (!inicializador.pronto()) {
            throw new RegraNegocioException("Estamos preparando os dados de demonstração. Tente de novo em alguns segundos.");
        }
        CatalogoDemo.Usuario usuario = CatalogoDemo.USUARIOS.stream()
                .filter(u -> u.persona() != null && u.chave().equals(pedido.persona()))
                .findFirst()
                .orElseThrow(() -> new NaoEncontradoException("Persona inexistente."));
        try {
            return auth.entrar(SemeadorDemo.email(usuario, props.demo().emailDomain()), props.demo().password());
        } catch (RestClientException e) {
            log.warn("Falha ao abrir sessão de demonstração: {}", e.getMessage());
            throw new RegraNegocioException("Não foi possível entrar agora. Tente de novo em instantes.");
        }
    }

    /** Volta os dados de demonstração ao estado inicial (útil antes de uma apresentação). */
    @PostMapping("/restauracao")
    @PreAuthorize("hasRole('GESTOR')")
    ResponseEntity<Void> restaurar() {
        if (!props.demo().enabled()) {
            throw new NaoEncontradoException("Modo demonstração desligado.");
        }
        inicializador.restaurarEmSegundoPlano();
        return ResponseEntity.accepted().build();
    }
}
