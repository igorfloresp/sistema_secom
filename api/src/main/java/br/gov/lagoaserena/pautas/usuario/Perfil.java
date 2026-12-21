package br.gov.lagoaserena.pautas.usuario;

import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.Papel;

public record Perfil(UUID id, String nome, String email, Papel papel, Integer secretariaId,
                     String cargo, String telefone, boolean ativo) {

    public UsuarioAtual comoUsuario() {
        return new UsuarioAtual(id, nome, email, papel, secretariaId);
    }
}
