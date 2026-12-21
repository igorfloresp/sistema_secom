package br.gov.lagoaserena.pautas.pauta.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.AcaoPauta;
import br.gov.lagoaserena.pautas.dominio.MotivoArquivamento;
import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.dominio.SituacaoSla;
import br.gov.lagoaserena.pautas.dominio.StatusPauta;
import br.gov.lagoaserena.pautas.dominio.TipoPauta;

/** Formatos de resposta da API de pautas. */
public final class Respostas {

    private Respostas() {
    }

    public record Secretaria(int id, String nome, String sigla, String cor) {
    }

    public record Pessoa(UUID id, String nome) {
    }

    public record PautaResumo(
            UUID id,
            String protocolo,
            String titulo,
            TipoPauta tipo,
            StatusPauta status,
            Secretaria secretaria,
            LocalDate dataEvento,
            LocalTime horaEvento,
            String local,
            OffsetDateTime criadaEm,
            OffsetDateTime atualizadaEm,
            SituacaoSla sla,
            Integer antecedenciaDiasUteis,
            boolean foraDoPrazo,
            boolean sigilosa,
            LocalDate embargoAte,
            Pessoa jornalista,
            String linkPublicacao,
            OffsetDateTime publicadaEm,
            Integer conflitos) {
    }

    public record Mensagem(long id, Pessoa autor, Papel autorPapel, String tipo, String texto, OffsetDateTime criadaEm) {
    }

    public record Evento(long id, Pessoa ator, String tipo, String descricao, boolean interno, OffsetDateTime criadoEm) {
    }

    public record PautaDetalhe(
            PautaResumo resumo,
            String descricao,
            String portaVozNome,
            String portaVozCargo,
            String contatoNome,
            String contatoTelefone,
            String publicoAlvo,
            String materiais,
            Pessoa autor,
            Pessoa editor,
            String orientacaoEditorial,
            MotivoArquivamento motivoCategoria,
            String motivoArquivamento,
            OffsetDateTime respondidaEm,
            long tempoAguardandoSecretariaSeg,
            List<Mensagem> mensagens,
            List<Evento> eventos,
            Set<AcaoPauta> acoes,
            List<PautaResumo> conflitos,
            int versao) {
    }

    public record Pagina<T>(List<T> itens, long total, int pagina, int tamanho) {
    }

    public record Jornalista(UUID id, String nome, String cargo, int emProducao, int publicadasUltimos30Dias) {
    }
}
