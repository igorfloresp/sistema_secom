package br.gov.lagoaserena.pautas.relatorio;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.function.Predicate;

import br.gov.lagoaserena.pautas.dominio.CalendarioUteis;
import br.gov.lagoaserena.pautas.dominio.MotivoArquivamento;
import br.gov.lagoaserena.pautas.dominio.RelogioSla;
import br.gov.lagoaserena.pautas.dominio.SituacaoSla;
import br.gov.lagoaserena.pautas.dominio.StatusPauta;
import br.gov.lagoaserena.pautas.pauta.Pauta;
import br.gov.lagoaserena.pautas.pauta.PautaRepository;
import br.gov.lagoaserena.pautas.pauta.PautaRepository.PautaLinha;
import br.gov.lagoaserena.pautas.pauta.dto.Respostas.Pessoa;
import br.gov.lagoaserena.pautas.pauta.dto.Respostas.Secretaria;
import br.gov.lagoaserena.pautas.secretaria.SecretariaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * O relatório que o Secretário de Comunicação montava à mão todo fim de mês:
 * quem mais divulgou, se a Secom responde no prazo e se as secretarias mandam
 * eventos com a antecedência combinada.
 */
@Service
public class RelatorioService {

    public record Indicadores(int recebidas, int publicadas, int arquivadas, int canceladas,
                              int respondidas, int respondidasNoPrazo, Double percentualSla,
                              Double horasUteisMediasResposta, int eventos, int eventosComAntecedencia,
                              Double percentualAntecedencia, Double diasUteisMediosAtePublicacao) {
    }

    public record LinhaSecretaria(Secretaria secretaria, int recebidas, int publicadas, int arquivadas,
                                  int eventos, int eventosComAntecedencia, Double percentualAntecedencia,
                                  int perguntasRecebidas, Double horasUteisMediasParaResponder) {
    }

    public record LinhaJornalista(Pessoa jornalista, int publicadas) {
    }

    public record Motivo(MotivoArquivamento categoria, int total) {
    }

    public record Dia(LocalDate data, int recebidas, int publicadas) {
    }

    public record Pendencias(int aguardandoSecom, int atrasadasAgora, int aguardandoSecretarias) {
    }

    public record Relatorio(YearMonth mes, Indicadores indicadores, Indicadores mesAnterior,
                            List<LinhaSecretaria> secretarias, List<LinhaJornalista> jornalistas,
                            List<Motivo> motivosArquivamento, List<Dia> dias, Pendencias pendenciasAgora,
                            List<String> destaques, OffsetDateTime geradoEm) {
    }

    private final PautaRepository repo;
    private final SecretariaRepository secretarias;
    private final CalendarioUteis calendario;
    private final RelogioSla relogioSla;
    private final Clock clock;

    public RelatorioService(PautaRepository repo, SecretariaRepository secretarias, CalendarioUteis calendario,
                            RelogioSla relogioSla, Clock clock) {
        this.repo = repo;
        this.secretarias = secretarias;
        this.calendario = calendario;
        this.relogioSla = relogioSla;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Relatorio mensal(YearMonth mes) {
        Periodo atual = Periodo.de(mes);
        Periodo anterior = Periodo.de(mes.minusMonths(1));
        List<PautaLinha> linhas = repo.movimentadasEntre(anterior.inicio(), atual.fim());

        Indicadores ind = indicadores(linhas, atual);
        Indicadores indAnterior = indicadores(linhas, anterior);
        List<LinhaSecretaria> porSecretaria = porSecretaria(linhas, atual);
        List<LinhaJornalista> porJornalista = porJornalista(linhas, atual);
        List<Motivo> motivos = motivos(linhas, atual);
        List<Dia> dias = dias(linhas, mes, atual);
        Pendencias pendencias = pendenciasAgora();

        return new Relatorio(mes, ind, indAnterior, porSecretaria, porJornalista, motivos, dias, pendencias,
                destaques(ind, indAnterior, porSecretaria, porJornalista, pendencias), OffsetDateTime.now(clock));
    }

    record Periodo(OffsetDateTime inicio, OffsetDateTime fim) {

        static Periodo de(YearMonth mes) {
            return new Periodo(mes.atDay(1).atStartOfDay(CalendarioUteis.FUSO).toOffsetDateTime(),
                    mes.plusMonths(1).atDay(1).atStartOfDay(CalendarioUteis.FUSO).toOffsetDateTime());
        }

        boolean contem(OffsetDateTime t) {
            return t != null && !t.isBefore(inicio) && t.isBefore(fim);
        }
    }

    private Indicadores indicadores(List<PautaLinha> linhas, Periodo per) {
        List<Pauta> recebidas = filtrar(linhas, p -> per.contem(p.criadaEm()));
        List<Pauta> publicadas = filtrar(linhas, p -> per.contem(p.publicadaEm()));
        List<Pauta> respondidas = filtrar(linhas, p -> per.contem(p.respondidaEm()) && p.slaCumprido() != null);
        List<Pauta> eventos = recebidas.stream().filter(p -> p.antecedenciaDiasUteis() != null).toList();

        int arquivadas = (int) recebidas.stream().filter(p -> p.status() == StatusPauta.ARQUIVADA
                && p.motivoCategoria() != MotivoArquivamento.CANCELADA_PELA_SECRETARIA).count();
        int canceladas = (int) recebidas.stream().filter(p -> p.motivoCategoria() == MotivoArquivamento.CANCELADA_PELA_SECRETARIA).count();
        int noPrazo = (int) respondidas.stream().filter(p -> Boolean.TRUE.equals(p.slaCumprido())).count();
        int comAntecedencia = (int) eventos.stream().filter(p -> !p.foraDoPrazo()).count();

        Double horasResposta = media(respondidas.stream().mapToDouble(p -> p.slaConsumidoSeg() / 3600.0).average());
        Double diasAtePublicacao = media(publicadas.stream()
                .mapToDouble(p -> calendario.tempoUtil(p.criadaEm().toInstant(), p.publicadaEm().toInstant()).toSeconds() / 86400.0)
                .average());

        return new Indicadores(recebidas.size(), publicadas.size(), arquivadas, canceladas, respondidas.size(), noPrazo,
                percentual(noPrazo, respondidas.size()), horasResposta, eventos.size(), comAntecedencia,
                percentual(comAntecedencia, eventos.size()), diasAtePublicacao);
    }

    private List<LinhaSecretaria> porSecretaria(List<PautaLinha> linhas, Periodo per) {
        List<LinhaSecretaria> resultado = new ArrayList<>();
        for (Secretaria s : secretarias.listar()) {
            List<Pauta> daSecretaria = filtrar(linhas, p -> p.secretariaId() == s.id());
            List<Pauta> recebidas = daSecretaria.stream().filter(p -> per.contem(p.criadaEm())).toList();
            int publicadas = (int) daSecretaria.stream().filter(p -> per.contem(p.publicadaEm())).count();
            int arquivadas = (int) recebidas.stream().filter(p -> p.status() == StatusPauta.ARQUIVADA).count();
            List<Pauta> eventos = recebidas.stream().filter(p -> p.antecedenciaDiasUteis() != null).toList();
            int comAntecedencia = (int) eventos.stream().filter(p -> !p.foraDoPrazo()).count();
            List<Pauta> comPergunta = recebidas.stream().filter(p -> p.aguardandoSeg() > 0).toList();
            Double horasParaResponder = media(comPergunta.stream().mapToDouble(p -> p.aguardandoSeg() / 3600.0).average());
            if (recebidas.isEmpty() && publicadas == 0) {
                continue;
            }
            resultado.add(new LinhaSecretaria(s, recebidas.size(), publicadas, arquivadas, eventos.size(), comAntecedencia,
                    percentual(comAntecedencia, eventos.size()), comPergunta.size(), horasParaResponder));
        }
        resultado.sort(Comparator.comparingInt(LinhaSecretaria::publicadas).reversed()
                .thenComparing(Comparator.comparingInt(LinhaSecretaria::recebidas).reversed()));
        return resultado;
    }

    private List<LinhaJornalista> porJornalista(List<PautaLinha> linhas, Periodo per) {
        Map<UUID, LinhaJornalista> mapa = new LinkedHashMap<>();
        for (PautaLinha l : linhas) {
            Pauta p = l.pauta();
            if (p.jornalistaId() != null && per.contem(p.publicadaEm())) {
                mapa.merge(p.jornalistaId(), new LinhaJornalista(new Pessoa(p.jornalistaId(), l.jornalistaNome()), 1),
                        (a, b) -> new LinhaJornalista(a.jornalista(), a.publicadas() + 1));
            }
        }
        return mapa.values().stream().sorted(Comparator.comparingInt(LinhaJornalista::publicadas).reversed()).toList();
    }

    private List<Motivo> motivos(List<PautaLinha> linhas, Periodo per) {
        Map<MotivoArquivamento, Integer> contagem = new EnumMap<>(MotivoArquivamento.class);
        for (PautaLinha l : linhas) {
            Pauta p = l.pauta();
            if (p.motivoCategoria() != null && per.contem(p.criadaEm())) {
                contagem.merge(p.motivoCategoria(), 1, Integer::sum);
            }
        }
        return contagem.entrySet().stream()
                .map(e -> new Motivo(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingInt(Motivo::total).reversed())
                .toList();
    }

    private List<Dia> dias(List<PautaLinha> linhas, YearMonth mes, Periodo per) {
        Map<LocalDate, int[]> porDia = new LinkedHashMap<>();
        for (int d = 1; d <= mes.lengthOfMonth(); d++) {
            porDia.put(mes.atDay(d), new int[2]);
        }
        for (PautaLinha l : linhas) {
            Pauta p = l.pauta();
            if (per.contem(p.criadaEm())) {
                porDia.get(p.criadaEm().atZoneSameInstant(CalendarioUteis.FUSO).toLocalDate())[0]++;
            }
            if (per.contem(p.publicadaEm())) {
                porDia.get(p.publicadaEm().atZoneSameInstant(CalendarioUteis.FUSO).toLocalDate())[1]++;
            }
        }
        return porDia.entrySet().stream().map(e -> new Dia(e.getKey(), e.getValue()[0], e.getValue()[1])).toList();
    }

    private Pendencias pendenciasAgora() {
        Instant agora = clock.instant();
        int naSecom = 0;
        int atrasadas = 0;
        int naSecretaria = 0;
        for (PautaLinha l : repo.emAbertoNaSecom()) {
            Pauta p = l.pauta();
            if (p.status() == StatusPauta.AGUARDANDO_SECRETARIA) {
                naSecretaria++;
                continue;
            }
            naSecom++;
            if (relogioSla.situacao(p.estadoSla(), p.status(), agora).estado() == SituacaoSla.Estado.ATRASADA) {
                atrasadas++;
            }
        }
        return new Pendencias(naSecom, atrasadas, naSecretaria);
    }

    /** Frases prontas para o Secretário levar ao prefeito. */
    private static List<String> destaques(Indicadores ind, Indicadores ant, List<LinhaSecretaria> secs,
                                          List<LinhaJornalista> jornalistas, Pendencias pend) {
        List<String> d = new ArrayList<>();
        if (ind.recebidas() == 0 && ind.publicadas() == 0) {
            d.add("Nenhuma pauta movimentada neste mês.");
            return d;
        }
        d.add("A Secom recebeu %d sugestões de pauta e publicou %d matérias%s."
                .formatted(ind.recebidas(), ind.publicadas(), variacao(ind.publicadas(), ant.publicadas())));
        secs.stream().filter(s -> s.publicadas() > 0).findFirst().ifPresent(s ->
                d.add("%s foi a secretaria que mais divulgou: %d matéria(s) publicada(s)."
                        .formatted(s.secretaria().nome(), s.publicadas())));
        if (ind.percentualSla() != null) {
            d.add("A Secom respondeu %s das sugestões em até 2 dias úteis (%d de %d)."
                    .formatted(pct(ind.percentualSla()), ind.respondidasNoPrazo(), ind.respondidas()));
        }
        if (ind.percentualAntecedencia() != null) {
            d.add("%s dos eventos chegaram com os 5 dias úteis de antecedência combinados."
                    .formatted(pct(ind.percentualAntecedencia())));
            secs.stream()
                    .filter(s -> s.eventos() >= 2 && s.percentualAntecedencia() != null && s.percentualAntecedencia() < 60)
                    .min(Comparator.comparingDouble(LinhaSecretaria::percentualAntecedencia))
                    .ifPresent(s -> d.add("Ponto de atenção: só %s dos eventos de %s chegaram no prazo."
                            .formatted(pct(s.percentualAntecedencia()), s.secretaria().nome())));
        }
        if (!jornalistas.isEmpty()) {
            LinhaJornalista top = jornalistas.get(0);
            d.add("%s foi o(a) jornalista com mais matérias publicadas (%d).".formatted(top.jornalista().nome(), top.publicadas()));
        }
        if (pend.atrasadasAgora() > 0) {
            d.add("Agora há %d pauta(s) com o prazo de resposta da Secom vencido.".formatted(pend.atrasadasAgora()));
        }
        return d;
    }

    private static String variacao(int atual, int anterior) {
        if (anterior == 0) {
            return "";
        }
        long v = Math.round((atual - anterior) * 100.0 / anterior);
        if (v == 0) {
            return " (estável em relação ao mês anterior)";
        }
        return " (%s%d%% em relação ao mês anterior)".formatted(v > 0 ? "+" : "", v);
    }

    private static String pct(double v) {
        return Math.round(v) + "%";
    }

    private static List<Pauta> filtrar(List<PautaLinha> linhas, Predicate<Pauta> criterio) {
        return linhas.stream().map(PautaLinha::pauta).filter(criterio).toList();
    }

    private static Double percentual(int parte, int total) {
        return total == 0 ? null : Math.round(parte * 1000.0 / total) / 10.0;
    }

    private static Double media(OptionalDouble v) {
        return v.isPresent() ? Math.round(v.getAsDouble() * 10) / 10.0 : null;
    }
}
