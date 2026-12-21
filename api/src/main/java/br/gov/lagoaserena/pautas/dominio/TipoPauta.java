package br.gov.lagoaserena.pautas.dominio;

public enum TipoPauta {
    EVENTO,
    CAMPANHA,
    SERVICO,
    COMUNICADO,
    OUTRO;

    /** Só eventos têm a regra de 5 dias úteis de antecedência. */
    public boolean exigeAntecedencia() {
        return this == EVENTO;
    }
}
