package br.gov.lagoaserena.pautas.equipe;

import java.time.OffsetDateTime;
import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.pauta.dto.Respostas.Secretaria;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Entradas e saídas da tela Equipe. */
public final class EquipeDtos {

    private EquipeDtos() {
    }

    /**
     * Uma pessoa da equipe, já com o que quem está olhando pode fazer com ela.
     *
     * @param eu          é a própria pessoa logada (não pode se desativar nem mudar o próprio papel)
     * @param protegido   pessoa do modo demonstração: fica intocada para não quebrar a apresentação
     * @param gerenciavel o papel de quem olha permite alterar o papel desta pessoa
     */
    public record Membro(UUID id, String nome, String email, Papel papel, Secretaria secretaria, String cargo,
                         String telefone, boolean ativo, boolean senhaProvisoria, OffsetDateTime desativadoEm,
                         int pautasEmProducao, boolean eu, boolean protegido, boolean gerenciavel) {
    }

    public record NovoMembro(
            @NotBlank(message = "Informe o nome") @Size(min = 3, max = 120, message = "O nome deve ter entre 3 e 120 caracteres") String nome,
            @NotBlank(message = "Informe o e-mail") @Email(message = "E-mail inválido") @Size(max = 254, message = "E-mail muito longo") String email,
            @NotNull(message = "Escolha o papel") Papel papel,
            Integer secretariaId,
            @Size(max = 80, message = "Cargo muito longo") String cargo,
            @Size(max = 30, message = "Telefone muito longo") String telefone) {
    }

    public record EdicaoMembro(
            @NotBlank(message = "Informe o nome") @Size(min = 3, max = 120, message = "O nome deve ter entre 3 e 120 caracteres") String nome,
            @NotNull(message = "Escolha o papel") Papel papel,
            Integer secretariaId,
            @Size(max = 80, message = "Cargo muito longo") String cargo,
            @Size(max = 30, message = "Telefone muito longo") String telefone) {
    }

    /** Mostrado uma única vez, para quem cadastrou repassar à pessoa. */
    public record Credenciais(Membro membro, String senhaProvisoria) {
    }

    public record NovaSenha(
            @NotBlank(message = "Informe a nova senha") @Size(min = 8, max = 72, message = "A senha deve ter entre 8 e 72 caracteres") String senha) {
    }
}
