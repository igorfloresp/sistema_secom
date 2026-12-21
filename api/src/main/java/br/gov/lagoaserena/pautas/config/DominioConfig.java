package br.gov.lagoaserena.pautas.config;

import java.time.Clock;

import br.gov.lagoaserena.pautas.dominio.CalendarioUteis;
import br.gov.lagoaserena.pautas.dominio.RelogioSla;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DominioConfig {

    @Bean
    Clock relogio() {
        return Clock.system(CalendarioUteis.FUSO);
    }

    @Bean
    CalendarioUteis calendarioUteis() {
        return new CalendarioUteis();
    }

    @Bean
    RelogioSla relogioSla(CalendarioUteis calendario) {
        return new RelogioSla(calendario);
    }
}
