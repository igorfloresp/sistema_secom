package br.gov.lagoaserena.pautas.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.dominio.TipoPauta;
import br.gov.lagoaserena.pautas.pauta.PautaService;
import br.gov.lagoaserena.pautas.pauta.dto.PautaRequest;
import br.gov.lagoaserena.pautas.pauta.dto.Requests;
import br.gov.lagoaserena.pautas.suporte.TesteIntegracao;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * "Cada secretaria só vê as próprias pautas" garantido NO BANCO.
 *
 * <p>O Supabase expõe o schema public pela API REST e pelo Realtime usando a anon key,
 * que é pública. Estes testes entram no Postgres exatamente como o PostgREST faz
 * ({@code SET ROLE authenticated} + JWT da sessão em {@code request.jwt.claims}), sem
 * passar pela API Java, e conferem que o RLS e as permissões seguram o acesso.
 */
class IsolamentoBancoRlsTest extends TesteIntegracao {

    @Autowired
    PautaService service;

    @Autowired
    DataSource dataSource;

    UsuarioAtual saude;
    UsuarioAtual saude2;
    UsuarioAtual obras;
    UsuarioAtual editor;
    UsuarioAtual jornalista;
    UsuarioAtual outroJornalista;
    UUID pautaSaude;
    UUID pautaObras;

    @BeforeEach
    void preparar() {
        limparBanco();
        saude = usuario("Marina", Papel.SECRETARIA, 1);
        saude2 = usuario("Outra assessora da Saúde", Papel.SECRETARIA, 1);
        obras = usuario("Carlos", Papel.SECRETARIA, 3);
        editor = usuario("Ricardo", Papel.EDITOR, null);
        jornalista = usuario("Paula", Papel.JORNALISTA, null);
        outroJornalista = usuario("Bruno", Papel.JORNALISTA, null);

        relogio.em("2026-03-02T09:00");
        pautaSaude = service.criar(pedido(TipoPauta.CAMPANHA, "Vacinação contra a gripe", LocalDate.of(2026, 3, 20)), saude);
        PautaRequest sigilosa = new PautaRequest(TipoPauta.EVENTO, "Anúncio do novo viaduto",
                "Anúncio que não pode circular antes da coletiva do prefeito, com investimento e prazo.",
                LocalDate.of(2026, 3, 20), java.time.LocalTime.of(10, 0), "Paço Municipal", "Carlos", "Secretário",
                "Carlos", "(11) 98765-4321", null, null, true, LocalDate.of(2026, 3, 20), null);
        pautaObras = service.criar(sigilosa, obras);

        relogio.em("2026-03-02T10:00");
        service.perguntar(pautaSaude, new Requests.Texto("Qual é o público prioritário?"), editor);
        service.anotar(pautaSaude, new Requests.Texto("Nota interna: cruzar com a agenda do prefeito."), editor);
        service.aprovar(pautaObras, new Requests.Aprovacao(jornalista.id(), "Aguardar o embargo."), editor);
    }

    @Test
    @DisplayName("Secretaria só enxerga as pautas da própria secretaria (nem a sigilosa de Obras)")
    void secretariaSoVeAsProprias() throws Exception {
        assertThat(ids(saude, "SELECT id FROM pautas")).containsExactly(pautaSaude);
        assertThat(ids(saude, "SELECT id FROM pautas WHERE id = '" + pautaObras + "'")).isEmpty();
        assertThat(ids(saude2, "SELECT id FROM pautas")).containsExactly(pautaSaude);
        assertThat(ids(obras, "SELECT id FROM pautas")).containsExactly(pautaObras);
    }

    @Test
    @DisplayName("Mensagens e histórico de outra secretaria ficam invisíveis; notas internas também")
    void mensagensEHistorico() throws Exception {
        assertThat(textos(saude, "SELECT tipo FROM pauta_mensagens")).containsExactly("PERGUNTA");
        assertThat(textos(obras, "SELECT tipo FROM pauta_mensagens")).isEmpty();
        assertThat(textos(editor, "SELECT tipo FROM pauta_mensagens")).containsExactlyInAnyOrder("PERGUNTA", "NOTA_INTERNA");

        assertThat(ids(saude, "SELECT pauta_id FROM pauta_eventos")).containsOnly(pautaSaude);
        assertThat(textos(saude, "SELECT tipo FROM pauta_eventos")).doesNotContain("NOTA");
        assertThat(ids(obras, "SELECT pauta_id FROM pauta_eventos")).containsOnly(pautaObras);
    }

    @Test
    @DisplayName("Notificações e perfis: cada um vê só o que é seu")
    void notificacoesEPerfis() throws Exception {
        assertThat(ids(saude, "SELECT usuario_id FROM notificacoes")).isNotEmpty().containsOnly(saude.id());
        assertThat(ids(obras, "SELECT usuario_id FROM notificacoes")).containsOnly(obras.id());
        assertThat(ids(saude, "SELECT id FROM perfis")).containsExactly(saude.id());
    }

    @Test
    @DisplayName("Jornalista vê só as pautas atribuídas a ele; editor vê todas")
    void jornalistaEEditor() throws Exception {
        assertThat(ids(jornalista, "SELECT id FROM pautas")).containsExactly(pautaObras);
        assertThat(ids(outroJornalista, "SELECT id FROM pautas")).isEmpty();
        assertThat(ids(editor, "SELECT id FROM pautas")).containsExactlyInAnyOrder(pautaSaude, pautaObras);
    }

    @Test
    @DisplayName("Sem login (anon key) não se lê nada")
    void anonimoNaoLeNada() throws Exception {
        assertThat(contar(null, "anon", "SELECT count(*) FROM pautas")).isZero();
        assertThat(contar(null, "anon", "SELECT count(*) FROM perfis")).isZero();
        assertThat(contar(null, "anon", "SELECT count(*) FROM secretarias")).isZero();
        assertThat(contar(null, "authenticated", "SELECT count(*) FROM pautas")).isZero(); // token sem usuário
    }

    @Test
    @DisplayName("Ninguém escreve direto no banco: nem mudar a secretaria de uma pauta, nem se promover a editor")
    void escritaDiretaNegada() {
        assertNegado(saude, "UPDATE pautas SET secretaria_id = 1 WHERE id = '" + pautaObras + "'");
        assertNegado(saude, "UPDATE pautas SET status = 'PUBLICADA' WHERE id = '" + pautaSaude + "'");
        assertNegado(saude, "DELETE FROM pautas WHERE id = '" + pautaSaude + "'");
        assertNegado(saude, "UPDATE perfis SET papel = 'EDITOR' WHERE id = '" + saude.id() + "'");
        assertNegado(saude, "INSERT INTO pauta_mensagens (pauta_id, autor_id, tipo, texto) VALUES ('"
                + pautaObras + "', '" + saude.id() + "', 'RESPOSTA', 'oi')");
        assertNegado(editor, "DELETE FROM pauta_eventos");
        assertNegado(saude, "SELECT * FROM flyway_schema_history");
        assertNegado(saude, "SELECT * FROM chaves_servidor");
        assertNegado(editor, "SELECT * FROM inscricoes_push");
    }

    @Test
    @DisplayName("Funções auxiliares não revelam nada de outra secretaria nem a quem não está logado")
    void funcoesAuxiliares() throws Exception {
        assertThat(textos(saude, "SELECT public.pode_ver_pauta('" + pautaObras + "')::text")).containsExactly("false");
        assertThat(textos(saude, "SELECT public.pode_ver_pauta('" + pautaSaude + "')::text")).containsExactly("true");
        assertThatThrownBy(() -> textos(null, "anon", "SELECT public.papel_atual()"))
                .isInstanceOf(SQLException.class)
                .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("42501"));
    }

    @Test
    @DisplayName("A trilha de auditoria é imutável até para o dono das tabelas")
    void auditoriaImutavel() {
        assertThatThrownBy(() -> jdbc.sql("UPDATE pauta_eventos SET descricao = 'apagado'").update())
                .hasMessageContaining("somente de inclusão");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM pauta_eventos").update())
                .hasMessageContaining("somente de inclusão");
    }

    @Test
    @DisplayName("O Realtime publica as notificações (que obedecem ao mesmo RLS)")
    void realtimePublicaNotificacoes() {
        Long publicadas = jdbc.sql("SELECT count(*) FROM pg_publication_tables WHERE pubname = 'supabase_realtime' AND tablename = 'notificacoes'")
                .query(Long.class).single();
        assertThat(publicadas).isEqualTo(1);
    }

    // ---- acesso "como o Supabase" --------------------------------------------------------------

    private interface Consulta<T> {
        T executar(Connection c) throws SQLException;
    }

    private <T> T comoSupabase(UUID usuario, String papel, Consulta<T> consulta) throws SQLException {
        try (Connection c = dataSource.getConnection()) {
            c.setAutoCommit(false);
            try (Statement s = c.createStatement()) {
                s.execute("SET LOCAL ROLE " + papel);
            }
            if (usuario != null) {
                try (PreparedStatement ps = c.prepareStatement("SELECT set_config('request.jwt.claims', ?, true)")) {
                    ps.setString(1, "{\"sub\":\"" + usuario + "\",\"role\":\"" + papel + "\"}");
                    ps.execute();
                }
            }
            try {
                return consulta.executar(c);
            } finally {
                c.rollback();
            }
        }
    }

    private List<UUID> ids(UsuarioAtual u, String sql) throws SQLException {
        return comoSupabase(u.id(), "authenticated", c -> {
            List<UUID> r = new ArrayList<>();
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
                while (rs.next()) r.add(rs.getObject(1, UUID.class));
            }
            return r;
        });
    }

    private List<String> textos(UsuarioAtual u, String sql) throws SQLException {
        return textos(u == null ? null : u.id(), "authenticated", sql);
    }

    private List<String> textos(UUID usuario, String papel, String sql) throws SQLException {
        return comoSupabase(usuario, papel, c -> {
            List<String> r = new ArrayList<>();
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
                while (rs.next()) r.add(rs.getString(1));
            }
            return r;
        });
    }

    private long contar(UUID usuario, String papel, String sql) throws SQLException {
        return comoSupabase(usuario, papel, c -> {
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
                rs.next();
                return rs.getLong(1);
            }
        });
    }

    private void assertNegado(UsuarioAtual u, String sql) {
        assertThatThrownBy(() -> comoSupabase(u.id(), "authenticated", c -> {
            try (Statement s = c.createStatement()) {
                return s.execute(sql);
            }
        }))
                .as(sql)
                .isInstanceOf(SQLException.class)
                .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("42501")); // insufficient_privilege
    }
}
