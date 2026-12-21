package br.gov.lagoaserena.pautas.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.StatusPauta;
import br.gov.lagoaserena.pautas.relatorio.RelatorioService;
import br.gov.lagoaserena.pautas.suporte.TesteIntegracao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Gera a demonstração inteira (≈ 95 dias de uso simulado) contra o banco real. Como o
 * semeador usa o mesmo PautaService das telas, este teste exercita centenas de ações
 * reais sob as regras de validação, prazo e auditoria.
 */
class SemeadorDemoTest extends TesteIntegracao {

    @Autowired
    SemeadorDemo semeador;

    @Autowired
    RelatorioService relatorios;

    @ParameterizedTest(name = "gerada em {0}")
    @ValueSource(strings = {"2026-12-21T10:00", "2026-09-15T07:30", "2027-01-04T18:45"})
    @DisplayName("A demonstração é gerada sem erros e cobre todos os perfis e situações")
    void geraDemonstracaoCompleta(String agora) {
        limparBanco();
        when(auth.usuariosPorEmail()).thenReturn(Map.of());
        when(auth.criarUsuario(any(), any(), any())).thenAnswer(i -> UUID.randomUUID());
        relogio.em(agora);

        semeador.semear(true);

        long total = jdbc.sql("SELECT count(*) FROM pautas").query(Long.class).single();
        assertThat(total).as("cerca de 60 por mês em ~3 meses").isBetween(120L, 260L);

        List<String> status = jdbc.sql("SELECT DISTINCT status FROM pautas").query(String.class).list();
        assertThat(status).containsExactlyInAnyOrder(
                java.util.Arrays.stream(StatusPauta.values()).map(Enum::name).toArray(String[]::new));

        assertThat(jdbc.sql("SELECT count(*) FROM pautas WHERE data_evento IS NULL OR local IS NULL").query(Long.class).single())
                .isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM pautas WHERE sigilosa").query(Long.class).single()).isPositive();
        assertThat(jdbc.sql("SELECT count(*) FROM pautas WHERE fora_do_prazo").query(Long.class).single()).isPositive();
        assertThat(jdbc.sql("SELECT count(*) FROM pautas WHERE status = 'PUBLICADA' AND link_publicacao NOT LIKE 'https://%'")
                .query(Long.class).single()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM perfis").query(Long.class).single())
                .isEqualTo(CatalogoDemo.USUARIOS.size());

        var r = relatorios.mensal(YearMonth.from(java.time.LocalDateTime.parse(agora)).minusMonths(1));
        assertThat(r.indicadores().recebidas()).isPositive();
        assertThat(r.indicadores().percentualSla()).isNotNull();
        assertThat(r.secretarias()).isNotEmpty();
        assertThat(r.destaques()).isNotEmpty();
    }
}
