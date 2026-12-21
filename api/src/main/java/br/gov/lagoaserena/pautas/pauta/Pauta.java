package br.gov.lagoaserena.pautas.pauta;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.CalendarioUteis;
import br.gov.lagoaserena.pautas.dominio.MotivoArquivamento;
import br.gov.lagoaserena.pautas.dominio.RelogioSla;
import br.gov.lagoaserena.pautas.dominio.StatusPauta;
import br.gov.lagoaserena.pautas.dominio.TipoPauta;

/** Linha da tabela pautas. Imutável: cada mudança gera uma nova instância via "with". */
public record Pauta(
        UUID id,
        long numero,
        int secretariaId,
        UUID autorId,
        TipoPauta tipo,
        String titulo,
        String descricao,
        LocalDate dataEvento,
        LocalTime horaEvento,
        String local,
        String portaVozNome,
        String portaVozCargo,
        String contatoNome,
        String contatoTelefone,
        String publicoAlvo,
        String materiais,
        boolean sigilosa,
        LocalDate embargoAte,
        StatusPauta status,
        UUID editorId,
        UUID jornalistaId,
        String orientacaoEditorial,
        String linkPublicacao,
        MotivoArquivamento motivoCategoria,
        String motivoArquivamento,
        Integer antecedenciaDiasUteis,
        boolean foraDoPrazo,
        long slaConsumidoSeg,
        OffsetDateTime slaRodandoDesde,
        OffsetDateTime respondidaEm,
        Boolean slaCumprido,
        long aguardandoSeg,
        OffsetDateTime aguardandoDesde,
        OffsetDateTime criadaEm,
        OffsetDateTime atualizadaEm,
        OffsetDateTime aprovadaEm,
        OffsetDateTime publicadaEm,
        OffsetDateTime arquivadaEm,
        int versao) {

    /** Protocolo legível, ex.: LS-2026-0042. */
    public String protocolo() {
        int ano = criadaEm.atZoneSameInstant(CalendarioUteis.FUSO).getYear();
        return "LS-%d-%04d".formatted(ano, numero);
    }

    public RelogioSla.Estado estadoSla() {
        return new RelogioSla.Estado(
                slaConsumidoSeg,
                slaRodandoDesde == null ? null : slaRodandoDesde.toInstant(),
                respondidaEm == null ? null : respondidaEm.toInstant(),
                slaCumprido);
    }
}
