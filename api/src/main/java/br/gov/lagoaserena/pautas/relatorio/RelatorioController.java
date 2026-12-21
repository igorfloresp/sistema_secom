package br.gov.lagoaserena.pautas.relatorio;

import java.time.Clock;
import java.time.YearMonth;

import br.gov.lagoaserena.pautas.dominio.RegraNegocioException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/relatorios")
public class RelatorioController {

    private final RelatorioService service;
    private final Clock clock;

    public RelatorioController(RelatorioService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    @GetMapping("/mensal")
    @PreAuthorize("hasAnyRole('EDITOR','GESTOR')")
    RelatorioService.Relatorio mensal(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        YearMonth atual = YearMonth.now(clock);
        YearMonth alvo = mes == null ? atual : mes;
        if (alvo.isAfter(atual) || alvo.isBefore(atual.minusYears(5))) {
            throw new RegraNegocioException("Mês fora do período disponível.");
        }
        return service.mensal(alvo);
    }
}
