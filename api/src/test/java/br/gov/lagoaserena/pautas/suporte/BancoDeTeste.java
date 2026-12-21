package br.gov.lagoaserena.pautas.suporte;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * Um Postgres de verdade, embutido, compartilhado por todos os testes de integração.
 *
 * <p>Antes das migrações, reproduz o que o Supabase traz de fábrica e que importa para
 * a segurança: os papéis {@code anon}/{@code authenticated}, o schema {@code auth} com
 * {@code auth.uid()} lendo o JWT da requisição (como o PostgREST faz) e os privilégios
 * padrão que liberam TUDO nas tabelas novas do schema public para esses papéis. Assim
 * os testes provam que as migrações fecham o acesso, em vez de partir de um banco
 * que já nasce fechado.
 */
public final class BancoDeTeste {

    private static final String AMBIENTE_SUPABASE = """
            CREATE ROLE anon NOLOGIN NOINHERIT;
            CREATE ROLE authenticated NOLOGIN NOINHERIT;
            CREATE ROLE service_role NOLOGIN NOINHERIT BYPASSRLS;
            CREATE SCHEMA auth;
            CREATE FUNCTION auth.uid() RETURNS uuid LANGUAGE sql STABLE AS $$
                SELECT coalesce(
                    nullif(current_setting('request.jwt.claim.sub', true), ''),
                    (nullif(current_setting('request.jwt.claims', true), '')::jsonb ->> 'sub')
                )::uuid
            $$;
            GRANT USAGE ON SCHEMA auth TO anon, authenticated, service_role;
            GRANT USAGE ON SCHEMA public TO anon, authenticated, service_role;
            ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO anon, authenticated, service_role;
            ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO anon, authenticated, service_role;
            ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON FUNCTIONS TO anon, authenticated, service_role;
            CREATE PUBLICATION supabase_realtime;
            """;

    private static EmbeddedPostgres banco;

    private BancoDeTeste() {
    }

    public static synchronized String url() {
        if (banco == null) {
            try {
                banco = EmbeddedPostgres.builder().start();
                try (Connection c = banco.getPostgresDatabase().getConnection(); Statement s = c.createStatement()) {
                    s.execute(AMBIENTE_SUPABASE);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            } catch (SQLException e) {
                throw new IllegalStateException("Falha ao preparar o banco de teste", e);
            }
        }
        return banco.getJdbcUrl("postgres", "postgres");
    }
}
