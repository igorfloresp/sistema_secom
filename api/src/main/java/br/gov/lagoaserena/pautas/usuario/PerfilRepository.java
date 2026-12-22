package br.gov.lagoaserena.pautas.usuario;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.Papel;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PerfilRepository {

    static final String CACHE = "perfis";

    private final JdbcClient jdbc;

    public PerfilRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Cacheable(CACHE)
    public Optional<Perfil> buscarAtivo(UUID id) {
        return jdbc.sql("SELECT * FROM perfis WHERE id = ? AND ativo")
                .param(id)
                .query(PerfilRepository::mapear)
                .optional();
    }

    /** Tira o perfil do cache: depois de desativar ou mudar o papel, vale já na próxima requisição. */
    @CacheEvict(CACHE)
    public void esquecer(UUID id) {
        // só a anotação importa
    }

    public List<Perfil> listarPorPapel(Papel papel) {
        return jdbc.sql("SELECT * FROM perfis WHERE papel = ? AND ativo ORDER BY nome")
                .param(papel.name())
                .query(PerfilRepository::mapear)
                .list();
    }

    public List<Perfil> listarDaSecretaria(int secretariaId) {
        return jdbc.sql("SELECT * FROM perfis WHERE papel = 'SECRETARIA' AND secretaria_id = ? AND ativo")
                .param(secretariaId)
                .query(PerfilRepository::mapear)
                .list();
    }

    public List<Perfil> listarDecisores() {
        return jdbc.sql("SELECT * FROM perfis WHERE papel IN ('EDITOR', 'GESTOR') AND ativo")
                .query(PerfilRepository::mapear)
                .list();
    }

    public void salvar(Perfil p) {
        jdbc.sql("""
                INSERT INTO perfis (id, nome, email, papel, secretaria_id, cargo, telefone, ativo)
                VALUES (:id, :nome, :email, :papel, :secretaria, :cargo, :telefone, :ativo)
                ON CONFLICT (id) DO UPDATE SET nome = EXCLUDED.nome, email = EXCLUDED.email, papel = EXCLUDED.papel,
                    secretaria_id = EXCLUDED.secretaria_id, cargo = EXCLUDED.cargo,
                    telefone = EXCLUDED.telefone, ativo = EXCLUDED.ativo
                """)
                .param("id", p.id())
                .param("nome", p.nome())
                .param("email", p.email())
                .param("papel", p.papel().name())
                .param("secretaria", p.secretariaId())
                .param("cargo", p.cargo())
                .param("telefone", p.telefone())
                .param("ativo", p.ativo())
                .update();
    }

    static Perfil mapear(ResultSet rs, int linha) throws SQLException {
        return new Perfil(
                rs.getObject("id", UUID.class),
                rs.getString("nome"),
                rs.getString("email"),
                Papel.valueOf(rs.getString("papel")),
                (Integer) rs.getObject("secretaria_id"),
                rs.getString("cargo"),
                rs.getString("telefone"),
                rs.getBoolean("ativo"));
    }
}
