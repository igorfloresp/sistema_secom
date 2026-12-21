package br.gov.lagoaserena.pautas.pauta.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import br.gov.lagoaserena.pautas.dominio.TipoPauta;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Dados de uma sugestão de pauta (criação e edição). {@code versao} só é usado na edição. */
public record PautaRequest(
        @NotNull(message = "Escolha o tipo da pauta") TipoPauta tipo,
        @NotBlank(message = "Informe um título") @Size(min = 5, max = 140, message = "O título deve ter entre 5 e 140 caracteres") String titulo,
        @NotBlank(message = "Descreva a pauta") @Size(min = 20, max = 5000, message = "A descrição deve ter entre 20 e 5000 caracteres") String descricao,
        LocalDate dataEvento,
        LocalTime horaEvento,
        @Size(max = 200, message = "Local muito longo") String local,
        @NotBlank(message = "Informe quem fala pela secretaria") @Size(max = 120) String portaVozNome,
        @NotBlank(message = "Informe o cargo do porta-voz") @Size(max = 120) String portaVozCargo,
        @NotBlank(message = "Informe o nome do contato") @Size(max = 120) String contatoNome,
        @NotBlank(message = "Informe o telefone do contato") @Size(max = 30) String contatoTelefone,
        @Size(max = 300) String publicoAlvo,
        @Size(max = 1000) String materiais,
        boolean sigilosa,
        LocalDate embargoAte,
        Integer versao) {
}
