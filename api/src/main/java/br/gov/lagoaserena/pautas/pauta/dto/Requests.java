package br.gov.lagoaserena.pautas.pauta.dto;

import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.MotivoArquivamento;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Corpos das ações sobre uma pauta. */
public final class Requests {

    private Requests() {
    }

    public record Texto(@NotBlank(message = "Escreva a mensagem") @Size(max = 3000) String texto) {
    }

    public record Aprovacao(@NotNull(message = "Escolha o jornalista") UUID jornalistaId,
                            @Size(max = 2000) String orientacao) {
    }

    public record Atribuicao(@NotNull(message = "Escolha o jornalista") UUID jornalistaId) {
    }

    public record Publicacao(
            @NotBlank(message = "Informe o link da matéria")
            @Size(max = 500)
            @Pattern(regexp = "^https://\\S+$", message = "O link deve começar com https://")
            String link) {
    }

    public record Arquivamento(@NotNull(message = "Escolha o motivo") MotivoArquivamento categoria,
                               @NotBlank(message = "Explique o motivo para a secretaria") @Size(max = 1000) String motivo) {
    }

    public record Cancelamento(@Size(max = 1000) String motivo) {
    }
}
