package br.gov.lagoaserena.pautas.equipe;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.Papel;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class EquipeRepository {

    /** Linha da tabela perfis com a carga de matérias em produção (só jornalistas têm). */
    record Linha(UUID id, String nome, String email, Papel papel, Integer secretariaId, String cargo, String telefone,
                 boolean ativo, boolean trocaSenhaPendente, OffsetDateTime desativadoEm, int emProducao) {
    }

    private static final String SELECT = """
            SELECT p.*,
                   (SELECT count(*) FROM pautas pa WHERE pa.jornalista_id = p.id AND pa.status = 'EM_PRODUCAO') AS em_producao
              FROM perfis p
            """;

    private final JdbcClient jdbc;

    public EquipeRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Linha> listar() {
        return jdbc.sql(SELECT + " ORDER BY p.ativo DESC, lower(p.nome)").query(EquipeRepository::mapear).list();
    }

    Optional<Linha> buscar(UUID id) {
        return jdbc.sql(SELECT + " WHERE p.id = ?").param(id).query(EquipeRepository::mapear).optional();
    }

    boolean emailEmUso(String email) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM perfis WHERE lower(email) = lower(?))")
                .param(email).query(Boolean.class).single();
    }

    void inserir(UUID id, String nome, String email, Papel papel, Integer secretariaId, String cargo, String telefone) {
        jdbc.sql("""
                INSERT INTO perfis (id, nome, email, papel, secretaria_id, cargo, telefone, ativo, troca_senha_pendente)
                VALUES (:id, :nome, :email, :papel, :secretaria, :cargo, :telefone, true, true)
                """)
                .param("id", id).param("nome", nome).param("email", email).param("papel", papel.name())
                .param("secretaria", secretariaId).param("cargo", cargo).param("telefone", telefone)
                .update();
    }

    void atualizar(UUID id, String nome, Papel papel, Integer secretariaId, String cargo, String telefone) {
        jdbc.sql("""
                UPDATE perfis SET nome = :nome, papel = :papel, secretaria_id = :secretaria, cargo = :cargo, telefone = :telefone
                 WHERE id = :id
                """)
                .param("id", id).param("nome", nome).param("papel", papel.name())
                .param("secretaria", secretariaId).param("cargo", cargo).param("telefone", telefone)
                .update();
    }

    void definirAtivo(UUID id, boolean ativo, OffsetDateTime agora) {
        jdbc.sql("UPDATE perfis SET ativo = :ativo, desativado_em = :quando WHERE id = :id")
                .param("id", id).param("ativo", ativo).param("quando", ativo ? null : agora)
                .update();
    }

    void marcarSenhaProvisoria(UUID id, boolean provisoria) {
        jdbc.sql("UPDATE perfis SET troca_senha_pendente = ? WHERE id = ?").param(provisoria).param(id).update();
    }

    boolean senhaProvisoria(UUID id) {
        return jdbc.sql("SELECT troca_senha_pendente FROM perfis WHERE id = ?")
                .param(id).query(Boolean.class).optional().orElse(false);
    }

    private static Linha mapear(java.sql.ResultSet rs, int n) throws java.sql.SQLException {
        return new Linha(
                rs.getObject("id", UUID.class),
                rs.getString("nome"),
                rs.getString("email"),
                Papel.valueOf(rs.getString("papel")),
                (Integer) rs.getObject("secretaria_id"),
                rs.getString("cargo"),
                rs.getString("telefone"),
                rs.getBoolean("ativo"),
                rs.getBoolean("troca_senha_pendente"),
                rs.getObject("desativado_em", OffsetDateTime.class),
                rs.getInt("em_producao"));
    }
}
