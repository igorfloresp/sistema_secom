package br.gov.lagoaserena.pautas.erro;

/** Outra pessoa alterou a pauta antes (controle de concorrência otimista). */
public class ConflitoException extends RuntimeException {

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
