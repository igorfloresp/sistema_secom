package br.gov.lagoaserena.pautas.config;

import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limite simples de requisições por IP em janelas de 1 minuto. Protege contra
 * abuso e força bruta sem depender de infraestrutura extra. Com uma única
 * instância (plano grátis do Render), o contador em memória é suficiente.
 */
@Component
public class LimiteRequisicoesFilter extends OncePerRequestFilter {

    private record Janela(long minuto, AtomicInteger contagem) {
    }

    private final Map<String, Janela> janelas = new ConcurrentHashMap<>();
    private final AppProperties props;
    private final Clock relogio;

    public LimiteRequisicoesFilter(AppProperties props, Clock relogio) {
        this.props = props;
        this.relogio = relogio;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        boolean demo = req.getRequestURI().startsWith("/api/demo/");
        int limite = demo ? props.rateLimit().demoRequestsPerMinute() : props.rateLimit().requestsPerMinute();
        String chave = (demo ? "demo:" : "api:") + ipCliente(req);
        long minuto = relogio.millis() / 60_000;

        Janela janela = janelas.compute(chave, (k, atual) ->
                atual == null || atual.minuto() != minuto ? new Janela(minuto, new AtomicInteger()) : atual);
        if (janela.contagem().incrementAndGet() > limite) {
            res.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            res.setHeader("Retry-After", "60");
            res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            res.getWriter().write("{\"title\":\"Muitas requisições\",\"status\":429,\"detail\":\"Aguarde um minuto e tente de novo.\"}");
            return;
        }
        chain.doFilter(req, res);
    }

    /** A Vercel sobrescreve X-Forwarded-For com o IP real do cliente; o primeiro item é ele. */
    static String ipCliente(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }

    @Scheduled(fixedRate = 120_000)
    void limparJanelasAntigas() {
        long minuto = relogio.millis() / 60_000;
        janelas.values().removeIf(j -> j.minuto() < minuto - 1);
    }
}
