package br.gov.lagoaserena.pautas.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AcaoPautaTest {

    @Test
    void secretariaNaoDecideSobreAPauta() {
        assertThat(AcaoPauta.disponiveis(StatusPauta.NOVA, Papel.SECRETARIA))
                .containsExactlyInAnyOrder(AcaoPauta.EDITAR, AcaoPauta.CANCELAR);
    }

    @Test
    void secretariaSoRespondeQuandoHaPergunta() {
        assertThat(AcaoPauta.RESPONDER.permitidaEm(StatusPauta.AGUARDANDO_SECRETARIA)).isTrue();
        assertThat(AcaoPauta.RESPONDER.permitidaEm(StatusPauta.EM_ANALISE)).isFalse();
    }

    @Test
    void editorTriaPautaNova() {
        assertThat(AcaoPauta.disponiveis(StatusPauta.NOVA, Papel.EDITOR))
                .contains(AcaoPauta.INICIAR_ANALISE, AcaoPauta.PERGUNTAR, AcaoPauta.APROVAR, AcaoPauta.ARQUIVAR)
                .doesNotContain(AcaoPauta.PUBLICAR, AcaoPauta.RESPONDER);
    }

    @Test
    void jornalistaPublicaOQueEstaEmProducao() {
        assertThat(AcaoPauta.disponiveis(StatusPauta.EM_PRODUCAO, Papel.JORNALISTA))
                .containsExactlyInAnyOrder(AcaoPauta.PUBLICAR, AcaoPauta.ANOTAR);
    }

    @Test
    void pautaEncerradaSoAceitaNotas() {
        for (Papel papel : Papel.values()) {
            assertThat(AcaoPauta.disponiveis(StatusPauta.PUBLICADA, papel)).isSubsetOf(AcaoPauta.ANOTAR);
            assertThat(AcaoPauta.disponiveis(StatusPauta.ARQUIVADA, papel)).isSubsetOf(AcaoPauta.ANOTAR);
        }
    }

    @Test
    void transicoesLevamAoStatusCerto() {
        assertThat(AcaoPauta.PERGUNTAR.destino(StatusPauta.EM_ANALISE)).isEqualTo(StatusPauta.AGUARDANDO_SECRETARIA);
        assertThat(AcaoPauta.APROVAR.destino(StatusPauta.NOVA)).isEqualTo(StatusPauta.EM_PRODUCAO);
        assertThat(AcaoPauta.EDITAR.destino(StatusPauta.AGUARDANDO_SECRETARIA)).isEqualTo(StatusPauta.AGUARDANDO_SECRETARIA);
    }
}
