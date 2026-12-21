package br.gov.lagoaserena.pautas.pauta;

import java.util.List;

import br.gov.lagoaserena.pautas.pauta.dto.Respostas;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jornalistas")
public class JornalistaController {

    private final PautaService service;

    public JornalistaController(PautaService service) {
        this.service = service;
    }

    /** Jornalistas com a carga atual, para o editor escolher a quem atribuir. */
    @GetMapping
    @PreAuthorize("hasAnyRole('EDITOR','GESTOR')")
    List<Respostas.Jornalista> listar() {
        return service.jornalistas();
    }
}
