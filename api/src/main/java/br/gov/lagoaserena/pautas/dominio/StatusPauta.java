package br.gov.lagoaserena.pautas.dominio;

import java.util.EnumSet;
import java.util.Set;

public enum StatusPauta {
    NOVA,
    EM_ANALISE,
    AGUARDANDO_SECRETARIA,
    EM_PRODUCAO,
    PUBLICADA,
    ARQUIVADA;

    /** Status em que a Secom ainda deve uma decisão (o relógio do SLA corre). */
    public boolean aguardaDecisaoDaSecom() {
        return this == NOVA || this == EM_ANALISE;
    }

    public boolean encerrada() {
        return this == PUBLICADA || this == ARQUIVADA;
    }

    public static Set<StatusPauta> emAberto() {
        return EnumSet.of(NOVA, EM_ANALISE, AGUARDANDO_SECRETARIA, EM_PRODUCAO);
    }
}
