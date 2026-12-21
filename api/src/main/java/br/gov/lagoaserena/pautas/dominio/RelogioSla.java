package br.gov.lagoaserena.pautas.dominio;

import java.time.Duration;
import java.time.Instant;

/**
 * Regras do SLA "a Secom responde toda sugestão em até 2 dias úteis".
 *
 * <ul>
 *   <li>O relógio começa no envio e para na decisão final (aprovar ou arquivar).</li>
 *   <li>Enquanto a pauta aguarda a secretaria responder uma pergunta, o relógio pausa:
 *       esse tempo não conta contra a Secom.</li>
 *   <li>Só conta tempo em dias úteis (ver {@link CalendarioUteis}).</li>
 * </ul>
 */
public final class RelogioSla {

    public static final Duration PRAZO = Duration.ofDays(2);
    public static final Duration ALERTA = Duration.ofDays(1);

    private final CalendarioUteis calendario;

    public RelogioSla(CalendarioUteis calendario) {
        this.calendario = calendario;
    }

    /** Estado persistido do relógio de uma pauta. */
    public record Estado(long consumidoSeg, Instant rodandoDesde, Instant respondidaEm, Boolean cumprido) {

        public static Estado iniciado(Instant agora) {
            return new Estado(0, agora, null, null);
        }

        public boolean rodando() {
            return rodandoDesde != null;
        }
    }

    public long consumidoAte(Estado e, Instant agora) {
        long base = e.consumidoSeg();
        if (e.rodando()) {
            base += calendario.tempoUtil(e.rodandoDesde(), agora).toSeconds();
        }
        return base;
    }

    public Estado pausar(Estado e, Instant agora) {
        if (!e.rodando()) {
            return e;
        }
        return new Estado(consumidoAte(e, agora), null, e.respondidaEm(), e.cumprido());
    }

    public Estado retomar(Estado e, Instant agora) {
        if (e.rodando() || e.respondidaEm() != null) {
            return e;
        }
        return new Estado(e.consumidoSeg(), agora, null, null);
    }

    /** Decisão final da Secom: congela o relógio e registra se o prazo foi cumprido. */
    public Estado encerrar(Estado e, Instant agora) {
        if (e.respondidaEm() != null) {
            return e;
        }
        long consumido = consumidoAte(e, agora);
        return new Estado(consumido, null, agora, consumido <= PRAZO.toSeconds());
    }

    /** Cancelamento pela secretaria: o SLA deixa de se aplicar. */
    public Estado descartar(Estado e, Instant agora) {
        return new Estado(consumidoAte(e, agora), null, null, null);
    }

    public SituacaoSla situacao(Estado e, StatusPauta status, Instant agora) {
        long consumido = consumidoAte(e, agora);
        long restante = PRAZO.toSeconds() - consumido;
        if (e.respondidaEm() != null) {
            var estado = Boolean.TRUE.equals(e.cumprido()) ? SituacaoSla.Estado.CUMPRIDA : SituacaoSla.Estado.DESCUMPRIDA;
            return new SituacaoSla(estado, null, restante, consumido);
        }
        if (status == StatusPauta.AGUARDANDO_SECRETARIA) {
            return new SituacaoSla(SituacaoSla.Estado.PAUSADA, null, restante, consumido);
        }
        if (!e.rodando()) {
            return new SituacaoSla(SituacaoSla.Estado.NAO_SE_APLICA, null, restante, consumido);
        }
        Instant prazo = calendario.somarTempoUtil(e.rodandoDesde(), PRAZO.minusSeconds(e.consumidoSeg()));
        SituacaoSla.Estado estado;
        if (restante <= 0) {
            estado = SituacaoSla.Estado.ATRASADA;
        } else if (restante <= ALERTA.toSeconds()) {
            estado = SituacaoSla.Estado.ATENCAO;
        } else {
            estado = SituacaoSla.Estado.NO_PRAZO;
        }
        return new SituacaoSla(estado, prazo, restante, consumido);
    }
}
