package br.gov.lagoaserena.pautas.dominio;

import static br.gov.lagoaserena.pautas.dominio.CalendarioUteisTest.sp;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RelogioSlaTest {

    private final CalendarioUteis cal = new CalendarioUteis();
    private final RelogioSla sla = new RelogioSla(cal);

    @Test
    void pautaRecemEnviadaEstaNoPrazo() {
        var e = RelogioSla.Estado.iniciado(sp("2026-03-06T17:00"));
        var s = sla.situacao(e, StatusPauta.NOVA, sp("2026-03-06T18:00"));
        assertThat(s.estado()).isEqualTo(SituacaoSla.Estado.NO_PRAZO);
        assertThat(s.prazo()).isEqualTo(sp("2026-03-10T17:00"));
    }

    @Test
    void faltandoMenosDeUmDiaUtilEntraEmAtencaoEDepoisAtrasa() {
        var e = RelogioSla.Estado.iniciado(sp("2026-03-02T10:00"));
        assertThat(sla.situacao(e, StatusPauta.NOVA, sp("2026-03-03T12:00")).estado()).isEqualTo(SituacaoSla.Estado.ATENCAO);
        assertThat(sla.situacao(e, StatusPauta.NOVA, sp("2026-03-04T10:01")).estado()).isEqualTo(SituacaoSla.Estado.ATRASADA);
    }

    @Test
    @DisplayName("O tempo com a secretaria respondendo não conta contra a Secom")
    void pausaNaoConsomePrazo() {
        var e = RelogioSla.Estado.iniciado(sp("2026-03-02T10:00"));
        e = sla.pausar(e, sp("2026-03-02T16:00"));          // 6h consumidas
        assertThat(e.consumidoSeg()).isEqualTo(Duration.ofHours(6).toSeconds());

        var pausada = sla.situacao(e, StatusPauta.AGUARDANDO_SECRETARIA, sp("2026-03-05T09:00"));
        assertThat(pausada.estado()).isEqualTo(SituacaoSla.Estado.PAUSADA);
        assertThat(pausada.consumidoSeg()).isEqualTo(Duration.ofHours(6).toSeconds());

        e = sla.retomar(e, sp("2026-03-05T10:00"));         // restam 42h
        var s = sla.situacao(e, StatusPauta.EM_ANALISE, sp("2026-03-05T10:00"));
        assertThat(s.prazo()).isEqualTo(sp("2026-03-09T04:00"));
        assertThat(s.restanteSeg()).isEqualTo(Duration.ofHours(42).toSeconds());
    }

    @Test
    void decisaoDentroDoPrazoCumpreOSla() {
        var e = RelogioSla.Estado.iniciado(sp("2026-03-02T10:00"));
        e = sla.encerrar(e, sp("2026-03-04T09:00"));        // 47h
        assertThat(e.cumprido()).isTrue();
        assertThat(sla.situacao(e, StatusPauta.EM_PRODUCAO, sp("2026-03-20T10:00")).estado()).isEqualTo(SituacaoSla.Estado.CUMPRIDA);
    }

    @Test
    void decisaoForaDoPrazoDescumpre() {
        var e = RelogioSla.Estado.iniciado(sp("2026-03-02T10:00"));
        e = sla.encerrar(e, sp("2026-03-04T11:00"));        // 49h
        assertThat(e.cumprido()).isFalse();
    }

    @Test
    void cancelamentoPelaSecretariaTiraASituacaoDoSla() {
        var e = sla.descartar(RelogioSla.Estado.iniciado(sp("2026-03-02T10:00")), sp("2026-03-02T12:00"));
        assertThat(e.cumprido()).isNull();
        assertThat(sla.situacao(e, StatusPauta.ARQUIVADA, sp("2026-03-09T12:00")).estado()).isEqualTo(SituacaoSla.Estado.NAO_SE_APLICA);
    }

    @Test
    void pausarDuasVezesNaoDuplicaConsumo() {
        var e = RelogioSla.Estado.iniciado(sp("2026-03-02T10:00"));
        e = sla.pausar(e, sp("2026-03-02T12:00"));
        e = sla.pausar(e, sp("2026-03-03T12:00"));
        assertThat(e.consumidoSeg()).isEqualTo(Duration.ofHours(2).toSeconds());
    }
}
