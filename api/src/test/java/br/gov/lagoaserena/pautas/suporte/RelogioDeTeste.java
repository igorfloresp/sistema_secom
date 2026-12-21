package br.gov.lagoaserena.pautas.suporte;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import br.gov.lagoaserena.pautas.dominio.CalendarioUteis;

/** Relógio que o teste controla, no fuso de Lagoa Serena. */
public final class RelogioDeTeste extends Clock {

    private volatile Instant agora = Instant.parse("2026-03-02T12:00:00Z");

    /** Ajusta para uma data e hora locais (America/Sao_Paulo), ex.: "2026-03-06T15:00". */
    public void em(String dataHoraLocal) {
        agora = LocalDateTime.parse(dataHoraLocal).atZone(CalendarioUteis.FUSO).toInstant();
    }

    public void em(Instant instante) {
        agora = instante;
    }

    @Override
    public ZoneId getZone() {
        return CalendarioUteis.FUSO;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        return agora;
    }
}
