package br.gov.lagoaserena.pautas.calendario;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import br.gov.lagoaserena.pautas.dominio.CalendarioUteis;
import br.gov.lagoaserena.pautas.dominio.RegraNegocioException;
import br.gov.lagoaserena.pautas.pauta.PautaRepository;
import br.gov.lagoaserena.pautas.pauta.PautaService;
import br.gov.lagoaserena.pautas.pauta.dto.Respostas.PautaResumo;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/calendario")
public class CalendarioController {

    public record Feriado(LocalDate data, String nome) {
    }

    public record Agenda(LocalDate inicio, LocalDate fim, List<PautaResumo> eventos, List<Feriado> feriados) {
    }

    private final PautaRepository repo;
    private final PautaService service;
    private final CalendarioUteis calendario;
    private final Clock clock;

    public CalendarioController(PautaRepository repo, PautaService service, CalendarioUteis calendario, Clock clock) {
        this.repo = repo;
        this.service = service;
        this.calendario = calendario;
        this.clock = clock;
    }

    /** Eventos aprovados ou em análise no período, já com o escopo do usuário aplicado. */
    @GetMapping
    public Agenda agenda(@AuthenticationPrincipal UsuarioAtual u,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        if (fim.isBefore(inicio) || ChronoUnit.DAYS.between(inicio, fim) > 62) {
            throw new RegraNegocioException("Período inválido (máximo de 62 dias).");
        }
        var agora = clock.instant();
        var eventos = repo.eventosNoPeriodo(inicio, fim, u).stream().map(l -> service.resumir(l, u, agora)).toList();
        return new Agenda(inicio, fim, eventos, feriadosEntre(inicio, fim));
    }

    /**
     * Feriados usados no cálculo de dias úteis. O formulário usa esta lista para mostrar a
     * antecedência na hora, sem duplicar a regra de feriados no frontend.
     */
    @GetMapping("/feriados")
    public ResponseEntity<List<Feriado>> feriados(@RequestParam(required = false) Integer ano) {
        int base = ano != null ? ano : LocalDate.now(clock).getYear();
        if (base < 2000 || base > 2100) {
            throw new RegraNegocioException("Ano inválido.");
        }
        List<Feriado> lista = new ArrayList<>();
        for (int a = base; a <= base + 1; a++) {
            for (Map.Entry<LocalDate, String> f : calendario.feriados(a).entrySet()) {
                lista.add(new Feriado(f.getKey(), f.getValue()));
            }
        }
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(12, TimeUnit.HOURS).cachePrivate()).body(lista);
    }

    private List<Feriado> feriadosEntre(LocalDate inicio, LocalDate fim) {
        List<Feriado> lista = new ArrayList<>();
        for (int a = inicio.getYear(); a <= fim.getYear(); a++) {
            calendario.feriados(a).forEach((data, nome) -> {
                if (!data.isBefore(inicio) && !data.isAfter(fim)) {
                    lista.add(new Feriado(data, nome));
                }
            });
        }
        return lista;
    }
}
