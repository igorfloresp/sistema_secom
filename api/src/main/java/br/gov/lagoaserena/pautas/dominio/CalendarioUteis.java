package br.gov.lagoaserena.pautas.dominio;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Calendário de dias úteis da Prefeitura de Lagoa Serena.
 *
 * <p>Dia útil é de segunda a sexta, exceto os feriados nacionais (fixos e móveis)
 * e o aniversário da cidade, em 14 de setembro.
 *
 * <p>Para o SLA, o "tempo útil" é contado em horas corridas apenas dentro dos dias
 * úteis: uma pauta enviada na sexta às 17h com prazo de 2 dias úteis vence na
 * terça às 17h. É uma regra fácil de explicar e de conferir.
 */
public final class CalendarioUteis {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final Map<Integer, Map<LocalDate, String>> cache = new ConcurrentHashMap<>();

    public Map<LocalDate, String> feriados(int ano) {
        return cache.computeIfAbsent(ano, CalendarioUteis::calcularFeriados);
    }

    public Optional<String> feriado(LocalDate data) {
        return Optional.ofNullable(feriados(data.getYear()).get(data));
    }

    public boolean ehDiaUtil(LocalDate data) {
        DayOfWeek dia = data.getDayOfWeek();
        return dia != DayOfWeek.SATURDAY && dia != DayOfWeek.SUNDAY && !feriados(data.getYear()).containsKey(data);
    }

    /** O n-ésimo dia útil depois de {@code inicio} (o próprio dia não conta). */
    public LocalDate somarDiasUteis(LocalDate inicio, int dias) {
        if (dias < 0) {
            throw new IllegalArgumentException("dias deve ser >= 0");
        }
        LocalDate data = inicio;
        int contados = 0;
        while (contados < dias) {
            data = data.plusDays(1);
            if (ehDiaUtil(data)) {
                contados++;
            }
        }
        return data;
    }

    /**
     * Dias úteis de antecedência entre o envio e o evento: conta os dias úteis no
     * intervalo (envio, evento]. Enviar na segunda para um evento na segunda
     * seguinte dá 5 dias úteis.
     */
    public int diasUteisEntre(LocalDate envio, LocalDate evento) {
        if (!evento.isAfter(envio)) {
            return 0;
        }
        int total = 0;
        for (LocalDate d = envio.plusDays(1); !d.isAfter(evento); d = d.plusDays(1)) {
            if (ehDiaUtil(d)) {
                total++;
            }
        }
        return total;
    }

    /** Quanto do intervalo [inicio, fim) caiu em dias úteis. */
    public Duration tempoUtil(Instant inicio, Instant fim) {
        if (!fim.isAfter(inicio)) {
            return Duration.ZERO;
        }
        LocalDate dia = inicio.atZone(FUSO).toLocalDate();
        LocalDate ultimo = fim.atZone(FUSO).toLocalDate();
        Duration total = Duration.ZERO;
        for (; !dia.isAfter(ultimo); dia = dia.plusDays(1)) {
            if (!ehDiaUtil(dia)) {
                continue;
            }
            Instant comecoDia = dia.atStartOfDay(FUSO).toInstant();
            Instant fimDia = dia.plusDays(1).atStartOfDay(FUSO).toInstant();
            Instant a = inicio.isAfter(comecoDia) ? inicio : comecoDia;
            Instant b = fim.isBefore(fimDia) ? fim : fimDia;
            if (b.isAfter(a)) {
                total = total.plus(Duration.between(a, b));
            }
        }
        return total;
    }

    /** O instante em que {@code duracao} de tempo útil terá passado a partir de {@code inicio}. */
    public Instant somarTempoUtil(Instant inicio, Duration duracao) {
        Duration restante = duracao;
        Instant cursor = inicio;
        while (true) {
            if (restante.isZero() || restante.isNegative()) {
                return cursor;
            }
            LocalDate dia = cursor.atZone(FUSO).toLocalDate();
            Instant fimDia = dia.plusDays(1).atStartOfDay(FUSO).toInstant();
            if (ehDiaUtil(dia)) {
                Duration disponivel = Duration.between(cursor, fimDia);
                if (restante.compareTo(disponivel) <= 0) {
                    return cursor.plus(restante);
                }
                restante = restante.minus(disponivel);
            }
            cursor = fimDia;
        }
    }

    private static Map<LocalDate, String> calcularFeriados(int ano) {
        Map<LocalDate, String> f = new TreeMap<>();
        LocalDate pascoa = pascoa(ano);
        f.put(LocalDate.of(ano, 1, 1), "Confraternização Universal");
        f.put(pascoa.minusDays(2), "Paixão de Cristo");
        f.put(LocalDate.of(ano, 4, 21), "Tiradentes");
        f.put(LocalDate.of(ano, 5, 1), "Dia do Trabalho");
        f.put(LocalDate.of(ano, 9, 7), "Independência do Brasil");
        f.put(LocalDate.of(ano, 9, 14), "Aniversário de Lagoa Serena");
        f.put(LocalDate.of(ano, 10, 12), "Nossa Senhora Aparecida");
        f.put(LocalDate.of(ano, 11, 2), "Finados");
        f.put(LocalDate.of(ano, 11, 15), "Proclamação da República");
        if (ano >= 2024) { // Lei 14.759/2023
            f.put(LocalDate.of(ano, 11, 20), "Dia Nacional de Zumbi e da Consciência Negra");
        }
        f.put(LocalDate.of(ano, 12, 25), "Natal");
        return Collections.unmodifiableMap(f);
    }

    /** Domingo de Páscoa pelo algoritmo de Meeus/Jones/Butcher (calendário gregoriano). */
    static LocalDate pascoa(int ano) {
        int a = ano % 19;
        int b = ano / 100;
        int c = ano % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int mes = (h + l - 7 * m + 114) / 31;
        int dia = ((h + l - 7 * m + 114) % 31) + 1;
        return LocalDate.of(ano, mes, dia);
    }
}
