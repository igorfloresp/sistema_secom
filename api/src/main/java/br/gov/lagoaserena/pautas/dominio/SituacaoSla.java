package br.gov.lagoaserena.pautas.dominio;

import java.time.Instant;

/**
 * Fotografia do SLA de resposta da Secom (2 dias úteis) num instante.
 *
 * @param estado        situação para o semáforo
 * @param prazo         quando vence (só com o relógio correndo)
 * @param restanteSeg   segundos úteis restantes (negativo = atrasada)
 * @param consumidoSeg  segundos úteis já consumidos pela Secom
 */
public record SituacaoSla(Estado estado, Instant prazo, long restanteSeg, long consumidoSeg) {

    public enum Estado {
        NO_PRAZO,
        ATENCAO,
        ATRASADA,
        PAUSADA,
        CUMPRIDA,
        DESCUMPRIDA,
        NAO_SE_APLICA
    }
}
