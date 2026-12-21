package br.gov.lagoaserena.pautas.pauta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.CalendarioUteis;
import br.gov.lagoaserena.pautas.dominio.MotivoArquivamento;
import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.dominio.RegraNegocioException;
import br.gov.lagoaserena.pautas.dominio.SituacaoSla;
import br.gov.lagoaserena.pautas.dominio.StatusPauta;
import br.gov.lagoaserena.pautas.dominio.TipoPauta;
import br.gov.lagoaserena.pautas.pauta.dto.PautaRequest;
import br.gov.lagoaserena.pautas.pauta.dto.Requests;
import br.gov.lagoaserena.pautas.pauta.dto.Respostas.PautaDetalhe;
import br.gov.lagoaserena.pautas.relatorio.RelatorioService;
import br.gov.lagoaserena.pautas.suporte.TesteIntegracao;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * O prazo de 2 dias úteis da Secom, de ponta a ponta (serviço + banco), com relógio controlado.
 * Convenção: cada dia útil vale 24 h de prazo; fins de semana e feriados não contam.
 * Datas de 2026: 06/03 é sexta; 03/04 é Sexta-feira da Paixão; 07/09 e 14/09 são segundas.
 */
class PrazoRespostaIntegracaoTest extends TesteIntegracao {

    private static final long HORA = 3600;

    @Autowired
    PautaService service;

    @Autowired
    RelatorioService relatorios;

    UsuarioAtual saude;
    UsuarioAtual editor;
    UsuarioAtual jornalista;

    @BeforeEach
    void preparar() {
        limparBanco();
        saude = usuario("Marina", Papel.SECRETARIA, 1);
        editor = usuario("Ricardo", Papel.EDITOR, null);
        jornalista = usuario("Paula", Papel.JORNALISTA, null);
    }

    private UUID criarEm(String quando) {
        relogio.em(quando);
        return service.criar(pedido(TipoPauta.CAMPANHA, "Campanha de vacinação", LocalDate.of(2026, 12, 1)), saude);
    }

    private SituacaoSla sla(UUID id, String quando) {
        relogio.em(quando);
        return service.detalhar(id, editor).resumo().sla();
    }

    private static LocalDateTime local(SituacaoSla s) {
        return LocalDateTime.ofInstant(s.prazo(), CalendarioUteis.FUSO);
    }

    @Test
    @DisplayName("Sem pausa: enviada sexta 15h, vence terça 15h; aprovar na quarta descumpre")
    void semPausa() {
        UUID id = criarEm("2026-03-06T15:00");
        assertThat(local(sla(id, "2026-03-06T15:00"))).isEqualTo("2026-03-10T15:00");

        SituacaoSla segundaTarde = sla(id, "2026-03-09T16:00"); // 9 h (sex) + 16 h (seg) = 25 h
        assertThat(segundaTarde.estado()).isEqualTo(SituacaoSla.Estado.ATENCAO);
        assertThat(segundaTarde.restanteSeg()).isEqualTo(23 * HORA);

        assertThat(sla(id, "2026-03-10T15:01").estado()).isEqualTo(SituacaoSla.Estado.ATRASADA);

        relogio.em("2026-03-11T09:00"); // 9 + 24 + 24 + 9 = 66 h
        service.aprovar(id, new Requests.Aprovacao(jornalista.id(), null), editor);
        SituacaoSla fim = service.detalhar(id, editor).resumo().sla();
        assertThat(fim.estado()).isEqualTo(SituacaoSla.Estado.DESCUMPRIDA);
        assertThat(fim.consumidoSeg()).isEqualTo(66 * HORA);
    }

    @Test
    @DisplayName("Com pausa: o tempo com a secretaria não conta e o prazo é empurrado")
    void pausaEnquantoAguardaSecretaria() {
        UUID id = criarEm("2026-03-06T15:00");

        relogio.em("2026-03-09T10:00"); // consumido: 9 h (sex) + 10 h (seg) = 19 h
        service.perguntar(id, new Requests.Texto("Qual o telefone do porta-voz?"), editor);

        SituacaoSla parada = sla(id, "2026-03-12T16:00"); // três dias depois, ainda pausado
        assertThat(parada.estado()).isEqualTo(SituacaoSla.Estado.PAUSADA);
        assertThat(parada.consumidoSeg()).isEqualTo(19 * HORA);
        assertThat(parada.restanteSeg()).isEqualTo(29 * HORA);

        service.responder(id, new Requests.Texto("(11) 98765-4321, com a Ana."), saude);
        SituacaoSla retomada = sla(id, "2026-03-12T16:00");
        assertThat(retomada.estado()).isEqualTo(SituacaoSla.Estado.NO_PRAZO);
        // Restam 29 h: 8 h de quinta + 21 h de sexta.
        assertThat(local(retomada)).isEqualTo("2026-03-13T21:00");

        relogio.em("2026-03-13T20:00"); // 19 + 8 + 20 = 47 h: cumpriu, apesar de 5 dias úteis no calendário
        service.aprovar(id, new Requests.Aprovacao(jornalista.id(), null), editor);
        PautaDetalhe d = service.detalhar(id, editor);
        assertThat(d.resumo().sla().estado()).isEqualTo(SituacaoSla.Estado.CUMPRIDA);
        assertThat(d.resumo().sla().consumidoSeg()).isEqualTo(47 * HORA);
        // Parada com a secretaria: seg 10h → qui 16h = 14 + 24 + 24 + 16 = 78 h úteis.
        assertThat(d.tempoAguardandoSecretariaSeg()).isEqualTo(78 * HORA);
    }

    @Test
    @DisplayName("Várias idas e vindas: só soma o tempo em que a pauta estava com a Secom")
    void variasPerguntas() {
        UUID id = criarEm("2026-03-02T09:00");
        relogio.em("2026-03-02T13:00"); // 4 h
        service.perguntar(id, new Requests.Texto("Qual o local exato?"), editor);
        relogio.em("2026-03-02T18:00"); // segunda pergunta enquanto já aguarda: continua pausado
        service.perguntar(id, new Requests.Texto("E o horário?"), editor);
        relogio.em("2026-03-03T08:00");
        service.responder(id, new Requests.Texto("Praça da Matriz, às 10h."), saude);
        relogio.em("2026-03-03T10:00"); // +2 h = 6 h
        service.perguntar(id, new Requests.Texto("Quem fala pela secretaria?"), editor);
        relogio.em("2026-03-04T18:00");
        service.responder(id, new Requests.Texto("A secretária Ana Souza."), saude);

        SituacaoSla s = sla(id, "2026-03-04T20:00"); // +2 h = 8 h
        assertThat(s.consumidoSeg()).isEqualTo(8 * HORA);
        assertThat(s.estado()).isEqualTo(SituacaoSla.Estado.NO_PRAZO);
    }

    @Test
    @DisplayName("Arquivar por falta de retorno enquanto aguarda: só conta o tempo antes da pergunta")
    void arquivarSemRetorno() {
        UUID id = criarEm("2026-03-02T09:00");
        relogio.em("2026-03-02T10:00");
        service.perguntar(id, new Requests.Texto("Pode confirmar a data?"), editor);
        relogio.em("2026-03-16T10:00");
        service.arquivar(id, new Requests.Arquivamento(MotivoArquivamento.SEM_RETORNO, "Sem resposta em duas semanas."), editor);

        PautaDetalhe d = service.detalhar(id, saude);
        assertThat(d.resumo().status()).isEqualTo(StatusPauta.ARQUIVADA);
        assertThat(d.resumo().sla().estado()).isEqualTo(SituacaoSla.Estado.CUMPRIDA);
        assertThat(d.resumo().sla().consumidoSeg()).isEqualTo(HORA);
        assertThat(d.motivoArquivamento()).isEqualTo("Sem resposta em duas semanas.");
    }

    @Test
    @DisplayName("Feriado móvel no meio do prazo: Sexta-feira da Paixão (03/04/2026) não conta")
    void paixaoDeCristo() {
        UUID id = criarEm("2026-04-02T10:00"); // qui 14 h + seg 24 h + ter 10 h
        assertThat(local(sla(id, "2026-04-02T10:00"))).isEqualTo("2026-04-07T10:00");
    }

    @Test
    @DisplayName("Aniversário da cidade no meio do prazo: 14/09/2026 (segunda) não conta")
    void aniversarioDaCidade() {
        UUID id = criarEm("2026-09-11T12:00"); // sex 12 h + ter 24 h + qua 12 h
        assertThat(local(sla(id, "2026-09-11T12:00"))).isEqualTo("2026-09-16T12:00");
    }

    @Test
    @DisplayName("Enviada no sábado: o relógio só começa a correr na segunda")
    void enviadaNoFimDeSemana() {
        UUID id = criarEm("2026-03-07T11:00");
        SituacaoSla domingo = sla(id, "2026-03-08T23:00");
        assertThat(domingo.consumidoSeg()).isZero();
        assertThat(local(domingo)).isEqualTo("2026-03-11T00:00"); // seg 24 h + ter 24 h
    }

    @Test
    @DisplayName("Cancelada pela secretaria: o prazo deixa de valer e não entra no relatório")
    void canceladaNaoConta() {
        UUID id = criarEm("2026-03-02T09:00");
        relogio.em("2026-03-05T09:00");
        service.cancelar(id, new Requests.Cancelamento("Evento adiado"), saude);
        assertThat(service.detalhar(id, editor).resumo().sla().estado()).isEqualTo(SituacaoSla.Estado.NAO_SE_APLICA);
        var ind = relatorios.mensal(YearMonth.of(2026, 3)).indicadores();
        assertThat(ind.respondidas()).isZero();
        assertThat(ind.canceladas()).isEqualTo(1);
    }

    @Test
    @DisplayName("Antecedência de evento: o 14/09 e o 07/09 não contam como dias úteis")
    void antecedenciaComFeriadosDeSetembro() {
        relogio.em("2026-09-08T10:00"); // terça
        UUID dia15 = service.criar(pedido(TipoPauta.EVENTO, "Evento no dia 15", LocalDate.of(2026, 9, 15)), saude);
        UUID dia16 = service.criar(pedido(TipoPauta.EVENTO, "Evento no dia 16", LocalDate.of(2026, 9, 16)), saude);
        // (08/09, 15/09]: 09, 10, 11, 15 = 4 (12–13 fim de semana, 14 aniversário da cidade)
        assertThat(service.detalhar(dia15, editor).resumo().antecedenciaDiasUteis()).isEqualTo(4);
        assertThat(service.detalhar(dia15, editor).resumo().foraDoPrazo()).isTrue();
        assertThat(service.detalhar(dia16, editor).resumo().antecedenciaDiasUteis()).isEqualTo(5);
        assertThat(service.detalhar(dia16, editor).resumo().foraDoPrazo()).isFalse();

        relogio.em("2026-09-04T10:00"); // sexta antes da Independência
        UUID dia11 = service.criar(pedido(TipoPauta.EVENTO, "Evento no dia 11", LocalDate.of(2026, 9, 11)), saude);
        // (04/09, 11/09]: 08, 09, 10, 11 = 4 (07 é feriado)
        assertThat(service.detalhar(dia11, editor).resumo().antecedenciaDiasUteis()).isEqualTo(4);

        var ind = relatorios.mensal(YearMonth.of(2026, 9)).indicadores();
        assertThat(ind.eventos()).isEqualTo(3);
        assertThat(ind.eventosComAntecedencia()).isEqualTo(1);
    }

    @Test
    @DisplayName("Relatório do mês: um prazo cumprido (com pausa) e um descumprido = 50%")
    void relatorioDoMes() {
        pausaEnquantoAguardaSecretaria();
        UUID outra = criarEm("2026-03-16T09:00");
        relogio.em("2026-03-19T09:00");
        service.arquivar(outra, new Requests.Arquivamento(MotivoArquivamento.FORA_DO_ESCOPO, "Não é pauta da prefeitura."), editor);

        var ind = relatorios.mensal(YearMonth.of(2026, 3)).indicadores();
        assertThat(ind.recebidas()).isEqualTo(2);
        assertThat(ind.respondidas()).isEqualTo(2);
        assertThat(ind.respondidasNoPrazo()).isEqualTo(1);
        assertThat(ind.percentualSla()).isEqualTo(50.0);
        assertThat(ind.arquivadas()).isEqualTo(1);
    }

    @Test
    @DisplayName("Barra o envio sem o básico ou com texto do modelo")
    void barraEnvioIncompleto() {
        relogio.em("2026-03-02T09:00");
        PautaRequest base = pedido(TipoPauta.CAMPANHA, "Campanha do agasalho", LocalDate.of(2026, 3, 20));

        assertThatThrownBy(() -> service.criar(comLocal(base, "   "), saude))
                .isInstanceOf(RegraNegocioException.class).hasMessageContaining("local");
        assertThatThrownBy(() -> service.criar(comData(base, null), saude))
                .isInstanceOf(RegraNegocioException.class).hasMessageContaining("Informe a data");
        assertThatThrownBy(() -> service.criar(comTelefone(base, "[telefone]"), saude))
                .isInstanceOf(RegraNegocioException.class).hasMessageContaining("campo do modelo");
        assertThatThrownBy(() -> service.criar(comLocal(base, "Escola [nome da escola]"), saude))
                .isInstanceOf(RegraNegocioException.class).hasMessageContaining("campo do modelo");
        assertThatThrownBy(() -> service.criar(comData(base, LocalDate.of(2026, 3, 1)), saude))
                .isInstanceOf(RegraNegocioException.class).hasMessageContaining("já passou");
        assertThat(jdbc.sql("SELECT count(*) FROM pautas").query(Long.class).single()).isZero();
    }

    @Test
    @DisplayName("O banco também recusa pauta sem data ou local (segunda barreira)")
    void bancoRecusaSemBasico() {
        assertThatThrownBy(() -> jdbc.sql("""
                INSERT INTO pautas (secretaria_id, autor_id, tipo, titulo, descricao, porta_voz_nome, porta_voz_cargo,
                                    contato_nome, contato_telefone, status)
                VALUES (1, ?, 'CAMPANHA', 'Sem data nem local', 'Descrição com mais de vinte caracteres.', 'Ana', 'Secretária',
                        'Bruno', '(11) 98765-4321', 'NOVA')
                """).param(saude.id()).update())
                .hasMessageContaining("basico_completo");
    }

    @Test
    @DisplayName("Pausa não dura para sempre: o relógio volta só com a resposta, não com o tempo")
    void pausaLonga() {
        UUID id = criarEm("2026-03-02T09:00");
        relogio.em("2026-03-02T09:30");
        service.perguntar(id, new Requests.Texto("Pode mandar o release?"), editor);
        SituacaoSla meses = sla(id, "2026-05-29T17:00");
        assertThat(meses.estado()).isEqualTo(SituacaoSla.Estado.PAUSADA);
        assertThat(Duration.ofSeconds(meses.consumidoSeg())).isEqualTo(Duration.ofMinutes(30));
    }

    private static PautaRequest comLocal(PautaRequest r, String local) {
        return new PautaRequest(r.tipo(), r.titulo(), r.descricao(), r.dataEvento(), r.horaEvento(), local,
                r.portaVozNome(), r.portaVozCargo(), r.contatoNome(), r.contatoTelefone(), r.publicoAlvo(),
                r.materiais(), r.sigilosa(), r.embargoAte(), r.versao());
    }

    private static PautaRequest comData(PautaRequest r, LocalDate data) {
        return new PautaRequest(r.tipo(), r.titulo(), r.descricao(), data, r.horaEvento(), r.local(),
                r.portaVozNome(), r.portaVozCargo(), r.contatoNome(), r.contatoTelefone(), r.publicoAlvo(),
                r.materiais(), r.sigilosa(), r.embargoAte(), r.versao());
    }

    private static PautaRequest comTelefone(PautaRequest r, String telefone) {
        return new PautaRequest(r.tipo(), r.titulo(), r.descricao(), r.dataEvento(), r.horaEvento(), r.local(),
                r.portaVozNome(), r.portaVozCargo(), r.contatoNome(), telefone, r.publicoAlvo(),
                r.materiais(), r.sigilosa(), r.embargoAte(), r.versao());
    }
}
