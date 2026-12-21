package br.gov.lagoaserena.pautas.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CalendarioUteisTest {

    private final CalendarioUteis cal = new CalendarioUteis();

    static Instant sp(String dataHora) {
        return LocalDateTime.parse(dataHora).atZone(CalendarioUteis.FUSO).toInstant();
    }

    @ParameterizedTest(name = "Páscoa de {0} = {1}")
    @CsvSource({"2024,2024-03-31", "2025,2025-04-20", "2026,2026-04-05", "2027,2027-03-28", "2030,2030-04-21"})
    void calculaPascoa(int ano, LocalDate esperado) {
        assertThat(CalendarioUteis.pascoa(ano)).isEqualTo(esperado);
    }

    @Test
    @DisplayName("Feriados fixos, móveis e o aniversário da cidade não são dias úteis")
    void feriados() {
        assertThat(cal.ehDiaUtil(LocalDate.of(2026, 4, 3))).as("Paixão de Cristo").isFalse();
        assertThat(cal.ehDiaUtil(LocalDate.of(2026, 9, 14))).as("Aniversário de Lagoa Serena (segunda)").isFalse();
        assertThat(cal.ehDiaUtil(LocalDate.of(2026, 11, 20))).as("Consciência Negra (sexta)").isFalse();
        assertThat(cal.ehDiaUtil(LocalDate.of(2023, 11, 20))).as("antes da Lei 14.759/2023").isTrue();
        assertThat(cal.ehDiaUtil(LocalDate.of(2026, 3, 7))).as("sábado").isFalse();
        assertThat(cal.ehDiaUtil(LocalDate.of(2026, 3, 9))).as("segunda comum").isTrue();
        assertThat(cal.feriado(LocalDate.of(2026, 9, 14))).contains("Aniversário de Lagoa Serena");
    }

    @Test
    @DisplayName("Lista completa de 2026: 9 feriados nacionais + Consciência Negra + 14/09, nem um a mais")
    void listaCompleta2026() {
        assertThat(cal.feriados(2026).keySet()).containsExactly(
                LocalDate.of(2026, 1, 1),   // Confraternização Universal
                LocalDate.of(2026, 4, 3),   // Paixão de Cristo (móvel: Páscoa − 2)
                LocalDate.of(2026, 4, 21),  // Tiradentes
                LocalDate.of(2026, 5, 1),   // Dia do Trabalho
                LocalDate.of(2026, 9, 7),   // Independência
                LocalDate.of(2026, 9, 14),  // Aniversário de Lagoa Serena
                LocalDate.of(2026, 10, 12), // Nossa Senhora Aparecida
                LocalDate.of(2026, 11, 2),  // Finados
                LocalDate.of(2026, 11, 15), // Proclamação da República
                LocalDate.of(2026, 11, 20), // Consciência Negra (Lei 14.759/2023)
                LocalDate.of(2026, 12, 25)); // Natal
    }

    @ParameterizedTest(name = "Paixão de Cristo de {0} = {1}")
    @CsvSource({"2024,2024-03-29", "2025,2025-04-18", "2026,2026-04-03", "2027,2027-03-26", "2028,2028-04-14"})
    void feriadoMovel(int ano, LocalDate esperado) {
        assertThat(cal.feriado(esperado)).contains("Paixão de Cristo");
        assertThat(cal.ehDiaUtil(esperado)).isFalse();
    }

    @Test
    @DisplayName("Carnaval e Corpus Christi são pontos facultativos, não feriados nacionais: contam como dia útil")
    void pontosFacultativosNaoSaoFeriados() {
        assertThat(cal.ehDiaUtil(LocalDate.of(2026, 2, 16))).as("segunda de Carnaval").isTrue();
        assertThat(cal.ehDiaUtil(LocalDate.of(2026, 2, 17))).as("terça de Carnaval").isTrue();
        assertThat(cal.ehDiaUtil(LocalDate.of(2026, 6, 4))).as("Corpus Christi").isTrue();
    }

    @Test
    @DisplayName("2026 tem 251 dias úteis: 261 dias de semana menos 10 feriados em dia de semana")
    void totalDoAno() {
        assertThat(cal.diasUteisEntre(LocalDate.of(2025, 12, 31), LocalDate.of(2026, 12, 31))).isEqualTo(251);
    }

    @Test
    @DisplayName("14/09 no domingo (2025) não tira dia útil; na segunda (2026), tira")
    void aniversarioNoFimDeSemana() {
        // (05/09/2025 sex, 12/09/2025 sex]: 08..12 = 5 (07/09 e 14/09 caem no domingo)
        assertThat(cal.diasUteisEntre(LocalDate.of(2025, 9, 5), LocalDate.of(2025, 9, 12))).isEqualTo(5);
        // (11/09/2026 sex, 18/09/2026 sex]: 15..18 = 4
        assertThat(cal.diasUteisEntre(LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 18))).isEqualTo(4);
    }

    @Test
    @DisplayName("Virada de ano: Natal e Confraternização somem do prazo")
    void viradaDeAno() {
        // qua 23/12/2026 + 5 dias úteis: 24, 28, 29, 30, 31 → 31/12; + 6 pula 01/01/2027 (sex) → 04/01
        assertThat(cal.somarDiasUteis(LocalDate.of(2026, 12, 23), 5)).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(cal.somarDiasUteis(LocalDate.of(2026, 12, 23), 6)).isEqualTo(LocalDate.of(2027, 1, 4));
        assertThat(cal.somarTempoUtil(sp("2026-12-24T12:00"), Duration.ofDays(2))).isEqualTo(sp("2026-12-29T12:00"));
    }

    @Test
    @DisplayName("Segunda para a segunda seguinte = 5 dias úteis de antecedência")
    void antecedenciaSemanaCheia() {
        assertThat(cal.diasUteisEntre(LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 9))).isEqualTo(5);
    }

    @Test
    @DisplayName("Semana com 7 de setembro e 14 de setembro perde dois dias úteis")
    void antecedenciaComFeriados() {
        assertThat(cal.diasUteisEntre(LocalDate.of(2026, 9, 4), LocalDate.of(2026, 9, 14))).isEqualTo(4);
        assertThat(cal.somarDiasUteis(LocalDate.of(2026, 9, 4), 5)).isEqualTo(LocalDate.of(2026, 9, 15));
    }

    @Test
    void eventoNoPassadoOuNoMesmoDiaTemAntecedenciaZero() {
        assertThat(cal.diasUteisEntre(LocalDate.of(2026, 3, 9), LocalDate.of(2026, 3, 9))).isZero();
        assertThat(cal.diasUteisEntre(LocalDate.of(2026, 3, 9), LocalDate.of(2026, 3, 2))).isZero();
    }

    @Test
    @DisplayName("Fim de semana não conta como tempo útil")
    void tempoUtilIgnoraFimDeSemana() {
        Duration d = cal.tempoUtil(sp("2026-03-06T17:00"), sp("2026-03-09T10:00"));
        assertThat(d).isEqualTo(Duration.ofHours(7 + 10));
    }

    @Test
    @DisplayName("Sexta 17h + 2 dias úteis = terça 17h")
    void somarTempoUtilAtravessaFimDeSemana() {
        assertThat(cal.somarTempoUtil(sp("2026-03-06T17:00"), Duration.ofDays(2))).isEqualTo(sp("2026-03-10T17:00"));
    }

    @Test
    @DisplayName("Envio no sábado começa a contar na segunda")
    void envioNoFimDeSemana() {
        assertThat(cal.somarTempoUtil(sp("2026-03-07T11:00"), Duration.ofDays(2))).isEqualTo(sp("2026-03-11T00:00"));
    }

    @Test
    void somarETempoUtilSaoInversos() {
        Instant inicio = sp("2026-09-03T15:30");
        Instant fim = cal.somarTempoUtil(inicio, Duration.ofHours(50));
        assertThat(cal.tempoUtil(inicio, fim)).isEqualTo(Duration.ofHours(50));
    }
}
