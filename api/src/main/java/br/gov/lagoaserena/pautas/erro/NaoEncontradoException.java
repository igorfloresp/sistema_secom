package br.gov.lagoaserena.pautas.erro;

/** Recurso inexistente ou fora do alcance do usuário (responde 404 nos dois casos, para não vazar existência). */
public class NaoEncontradoException extends RuntimeException {

    public NaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
