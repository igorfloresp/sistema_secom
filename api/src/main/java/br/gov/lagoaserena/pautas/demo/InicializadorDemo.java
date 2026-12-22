package br.gov.lagoaserena.pautas.demo;

import java.util.concurrent.atomic.AtomicBoolean;

import br.gov.lagoaserena.pautas.usuario.SupabaseAuthCliente;
import br.gov.lagoaserena.pautas.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Prepara o modo demonstração em segundo plano, sem atrasar a subida da API
 * (importante no plano grátis do Render), e restaura os dados toda madrugada.
 */
@Component
public class InicializadorDemo {

    private static final Logger log = LoggerFactory.getLogger(InicializadorDemo.class);

    private final AppProperties props;
    private final SemeadorDemo semeador;
    private final SupabaseAuthCliente auth;
    private final AtomicBoolean pronto = new AtomicBoolean(false);
    private final AtomicBoolean executando = new AtomicBoolean(false);

    public InicializadorDemo(AppProperties props, SemeadorDemo semeador, SupabaseAuthCliente auth) {
        this.props = props;
        this.semeador = semeador;
        this.auth = auth;
    }

    public boolean pronto() {
        return pronto.get();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void aoSubir() {
        if (!habilitado()) {
            return;
        }
        executar(false);
    }

    @Scheduled(cron = "0 0 4 * * *", zone = "America/Sao_Paulo")
    public void restaurarDeMadrugada() {
        if (habilitado()) {
            executar(true);
        }
    }

    public void restaurarEmSegundoPlano() {
        executar(true);
    }

    private void executar(boolean recomecar) {
        if (!executando.compareAndSet(false, true)) {
            return;
        }
        Thread.ofVirtual().name("semeador-demo").start(() -> {
            try {
                semeador.semear(recomecar);
                pronto.set(true);
            } catch (RuntimeException e) {
                log.error("Falha ao preparar o modo demonstração", e);
            } finally {
                executando.set(false);
            }
        });
    }

    private boolean habilitado() {
        if (!props.demo().enabled()) {
            return false;
        }
        if (!auth.configurado() || !StringUtils.hasText(props.demo().password())) {
            log.warn("DEMO_MODE ligado, mas faltam SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY ou DEMO_PASSWORD");
            return false;
        }
        return true;
    }
}
