package br.gov.lagoaserena.pautas.pauta;

import java.net.URI;
import java.util.Set;
import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.StatusPauta;
import br.gov.lagoaserena.pautas.pauta.dto.PautaRequest;
import br.gov.lagoaserena.pautas.pauta.dto.Requests;
import br.gov.lagoaserena.pautas.pauta.dto.Respostas;
import br.gov.lagoaserena.pautas.pauta.dto.Respostas.PautaDetalhe;
import br.gov.lagoaserena.pautas.pauta.dto.Respostas.PautaResumo;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Recursos de pauta. As ações de fluxo são sub-recursos com POST (ex.: /pautas/{id}/aprovacao),
 * o que deixa cada transição explícita, auditável e com seu próprio contrato de entrada.
 */
@RestController
@RequestMapping("/api/pautas")
@Validated
public class PautaController {

    private final PautaService service;

    public PautaController(PautaService service) {
        this.service = service;
    }

    @GetMapping
    Respostas.Pagina<PautaResumo> listar(@AuthenticationPrincipal UsuarioAtual u,
                                         @RequestParam(required = false) Set<StatusPauta> status,
                                         @RequestParam(required = false) Integer secretariaId,
                                         @RequestParam(required = false) @Size(max = 100) String busca,
                                         @RequestParam(defaultValue = "30") @Min(0) @Max(3650) int recentesDias,
                                         @RequestParam(defaultValue = "0") @Min(0) int pagina,
                                         @RequestParam(defaultValue = "100") @Min(1) @Max(200) int tamanho) {
        var filtro = new PautaRepository.Filtro(status, secretariaId, busca, recentesDias, pagina, tamanho);
        return service.listar(filtro, u);
    }

    @GetMapping("/{id}")
    PautaDetalhe detalhar(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAtual u) {
        return service.detalhar(id, u);
    }

    @PostMapping
    @PreAuthorize("hasRole('SECRETARIA')")
    ResponseEntity<PautaDetalhe> criar(@Valid @RequestBody PautaRequest req, @AuthenticationPrincipal UsuarioAtual u) {
        UUID id = service.criar(req, u);
        PautaDetalhe criada = service.detalhar(id, u);
        return ResponseEntity.created(URI.create("/api/pautas/" + id)).body(criada);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SECRETARIA')")
    PautaDetalhe editar(@PathVariable UUID id, @Valid @RequestBody PautaRequest req, @AuthenticationPrincipal UsuarioAtual u) {
        service.editar(id, req, u);
        return service.detalhar(id, u);
    }

    @PostMapping("/{id}/respostas")
    @PreAuthorize("hasRole('SECRETARIA')")
    PautaDetalhe responder(@PathVariable UUID id, @Valid @RequestBody Requests.Texto req, @AuthenticationPrincipal UsuarioAtual u) {
        service.responder(id, req, u);
        return service.detalhar(id, u);
    }

    @PostMapping("/{id}/cancelamento")
    @PreAuthorize("hasRole('SECRETARIA')")
    PautaDetalhe cancelar(@PathVariable UUID id, @Valid @RequestBody Requests.Cancelamento req, @AuthenticationPrincipal UsuarioAtual u) {
        service.cancelar(id, req, u);
        return service.detalhar(id, u);
    }

    @PostMapping("/{id}/analise")
    @PreAuthorize("hasAnyRole('EDITOR','GESTOR')")
    PautaDetalhe iniciarAnalise(@PathVariable UUID id, @AuthenticationPrincipal UsuarioAtual u) {
        service.iniciarAnalise(id, u);
        return service.detalhar(id, u);
    }

    @PostMapping("/{id}/perguntas")
    @PreAuthorize("hasAnyRole('EDITOR','GESTOR')")
    PautaDetalhe perguntar(@PathVariable UUID id, @Valid @RequestBody Requests.Texto req, @AuthenticationPrincipal UsuarioAtual u) {
        service.perguntar(id, req, u);
        return service.detalhar(id, u);
    }

    @PostMapping("/{id}/aprovacao")
    @PreAuthorize("hasAnyRole('EDITOR','GESTOR')")
    PautaDetalhe aprovar(@PathVariable UUID id, @Valid @RequestBody Requests.Aprovacao req, @AuthenticationPrincipal UsuarioAtual u) {
        service.aprovar(id, req, u);
        return service.detalhar(id, u);
    }

    @PostMapping("/{id}/atribuicao")
    @PreAuthorize("hasAnyRole('EDITOR','GESTOR')")
    PautaDetalhe reatribuir(@PathVariable UUID id, @Valid @RequestBody Requests.Atribuicao req, @AuthenticationPrincipal UsuarioAtual u) {
        service.reatribuir(id, req, u);
        return service.detalhar(id, u);
    }

    @PostMapping("/{id}/publicacao")
    @PreAuthorize("hasAnyRole('EDITOR','GESTOR','JORNALISTA')")
    PautaDetalhe publicar(@PathVariable UUID id, @Valid @RequestBody Requests.Publicacao req, @AuthenticationPrincipal UsuarioAtual u) {
        service.publicar(id, req, u);
        return service.detalhar(id, u);
    }

    @PostMapping("/{id}/arquivamento")
    @PreAuthorize("hasAnyRole('EDITOR','GESTOR')")
    PautaDetalhe arquivar(@PathVariable UUID id, @Valid @RequestBody Requests.Arquivamento req, @AuthenticationPrincipal UsuarioAtual u) {
        service.arquivar(id, req, u);
        return service.detalhar(id, u);
    }

    @PostMapping("/{id}/notas")
    @PreAuthorize("hasAnyRole('EDITOR','GESTOR','JORNALISTA')")
    PautaDetalhe anotar(@PathVariable UUID id, @Valid @RequestBody Requests.Texto req, @AuthenticationPrincipal UsuarioAtual u) {
        service.anotar(id, req, u);
        return service.detalhar(id, u);
    }
}
