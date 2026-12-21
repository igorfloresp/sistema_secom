package br.gov.lagoaserena.pautas.usuario;

import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.Papel;

/** Quem está fazendo a requisição, já com papel e secretaria resolvidos. */
public record UsuarioAtual(UUID id, String nome, String email, Papel papel, Integer secretariaId) {

    public boolean ehSecom() {
        return papel.ehSecom();
    }
}
