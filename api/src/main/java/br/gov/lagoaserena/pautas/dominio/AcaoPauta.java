package br.gov.lagoaserena.pautas.dominio;

import java.util.EnumSet;
import java.util.Set;

import static br.gov.lagoaserena.pautas.dominio.StatusPauta.AGUARDANDO_SECRETARIA;
import static br.gov.lagoaserena.pautas.dominio.StatusPauta.EM_ANALISE;
import static br.gov.lagoaserena.pautas.dominio.StatusPauta.EM_PRODUCAO;
import static br.gov.lagoaserena.pautas.dominio.StatusPauta.NOVA;

/**
 * Ações sobre uma pauta: de onde cada uma pode partir, para onde leva e quem pode executá-la.
 * Concentrar a máquina de estados aqui deixa as regras num só lugar e fáceis de testar.
 */
public enum AcaoPauta {
    INICIAR_ANALISE(EnumSet.of(NOVA), EM_ANALISE, EnumSet.of(Papel.EDITOR, Papel.GESTOR)),
    PERGUNTAR(EnumSet.of(NOVA, EM_ANALISE, AGUARDANDO_SECRETARIA), AGUARDANDO_SECRETARIA, EnumSet.of(Papel.EDITOR, Papel.GESTOR)),
    RESPONDER(EnumSet.of(AGUARDANDO_SECRETARIA), EM_ANALISE, EnumSet.of(Papel.SECRETARIA)),
    EDITAR(EnumSet.of(NOVA, EM_ANALISE, AGUARDANDO_SECRETARIA), null, EnumSet.of(Papel.SECRETARIA)),
    APROVAR(EnumSet.of(NOVA, EM_ANALISE), EM_PRODUCAO, EnumSet.of(Papel.EDITOR, Papel.GESTOR)),
    REATRIBUIR(EnumSet.of(EM_PRODUCAO), EM_PRODUCAO, EnumSet.of(Papel.EDITOR, Papel.GESTOR)),
    PUBLICAR(EnumSet.of(EM_PRODUCAO), StatusPauta.PUBLICADA, EnumSet.of(Papel.EDITOR, Papel.GESTOR, Papel.JORNALISTA)),
    ARQUIVAR(EnumSet.of(NOVA, EM_ANALISE, AGUARDANDO_SECRETARIA), StatusPauta.ARQUIVADA, EnumSet.of(Papel.EDITOR, Papel.GESTOR)),
    CANCELAR(EnumSet.of(NOVA, EM_ANALISE, AGUARDANDO_SECRETARIA), StatusPauta.ARQUIVADA, EnumSet.of(Papel.SECRETARIA)),
    ANOTAR(EnumSet.allOf(StatusPauta.class), null, EnumSet.of(Papel.EDITOR, Papel.GESTOR, Papel.JORNALISTA));

    private final Set<StatusPauta> origens;
    private final StatusPauta destino;
    private final Set<Papel> papeis;

    AcaoPauta(Set<StatusPauta> origens, StatusPauta destino, Set<Papel> papeis) {
        this.origens = origens;
        this.destino = destino;
        this.papeis = papeis;
    }

    public boolean permitidaEm(StatusPauta status) {
        return origens.contains(status);
    }

    public boolean permitidaPara(Papel papel) {
        return papeis.contains(papel);
    }

    /** Status resultante; ações que não mudam o status devolvem o atual. */
    public StatusPauta destino(StatusPauta atual) {
        return destino == null ? atual : destino;
    }

    public static Set<AcaoPauta> disponiveis(StatusPauta status, Papel papel) {
        Set<AcaoPauta> acoes = EnumSet.noneOf(AcaoPauta.class);
        for (AcaoPauta a : values()) {
            if (a.permitidaEm(status) && a.permitidaPara(papel)) {
                acoes.add(a);
            }
        }
        return acoes;
    }
}
