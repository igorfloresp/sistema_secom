package br.gov.lagoaserena.pautas.dominio;

/** Violação de regra de negócio: vira HTTP 422 com a mensagem para o usuário. */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
