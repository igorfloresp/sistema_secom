-- Segunda barreira de isolamento: Row Level Security no Supabase.
--
-- A API Java acessa o banco como dona das tabelas e aplica as regras de acesso.
-- Ainda assim, o Supabase expõe o schema public pela API REST (PostgREST) e pelo
-- Realtime. As políticas abaixo garantem que, mesmo por esses caminhos, cada
-- secretaria só enxergue as próprias pautas e ninguém consiga escrever direto.
--
-- O bloco só roda quando existe o schema "auth" (Supabase), assim a mesma
-- migração funciona num Postgres local de desenvolvimento.

DO $migracao$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_namespace WHERE nspname = 'auth') THEN
        RAISE NOTICE 'Schema auth ausente: políticas do Supabase não aplicadas.';
        RETURN;
    END IF;

    CREATE OR REPLACE FUNCTION public.papel_atual() RETURNS text
        LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public
    AS $f$ SELECT papel FROM perfis WHERE id = auth.uid() AND ativo $f$;

    CREATE OR REPLACE FUNCTION public.secretaria_atual() RETURNS integer
        LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public
    AS $f$ SELECT secretaria_id FROM perfis WHERE id = auth.uid() AND ativo $f$;

    CREATE OR REPLACE FUNCTION public.pode_ver_pauta(p_pauta uuid) RETURNS boolean
        LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public
    AS $f$
        SELECT EXISTS (
            SELECT 1 FROM pautas p
             WHERE p.id = p_pauta
               AND (   public.papel_atual() IN ('EDITOR', 'GESTOR')
                    OR (public.papel_atual() = 'SECRETARIA' AND p.secretaria_id = public.secretaria_atual())
                    OR (public.papel_atual() = 'JORNALISTA' AND p.jornalista_id = auth.uid()))
        )
    $f$;

    -- Funções novas nascem executáveis por PUBLIC (e o Supabase ainda concede a anon):
    -- só quem está logado precisa delas, e elas só revelam dados do próprio usuário.
    REVOKE EXECUTE ON FUNCTION public.papel_atual(), public.secretaria_atual(), public.pode_ver_pauta(uuid) FROM PUBLIC, anon;
    GRANT  EXECUTE ON FUNCTION public.papel_atual(), public.secretaria_atual(), public.pode_ver_pauta(uuid) TO authenticated;

    ALTER TABLE secretarias     ENABLE ROW LEVEL SECURITY;
    ALTER TABLE perfis          ENABLE ROW LEVEL SECURITY;
    ALTER TABLE pautas          ENABLE ROW LEVEL SECURITY;
    ALTER TABLE pauta_mensagens ENABLE ROW LEVEL SECURITY;
    ALTER TABLE pauta_eventos   ENABLE ROW LEVEL SECURITY;
    ALTER TABLE notificacoes    ENABLE ROW LEVEL SECURITY;

    -- Leitura apenas; nenhuma política de escrita = escrita negada pelo PostgREST.
    CREATE POLICY secretarias_leitura ON secretarias FOR SELECT TO authenticated USING (true);

    CREATE POLICY perfis_leitura ON perfis FOR SELECT TO authenticated
        USING (id = auth.uid() OR public.papel_atual() IN ('EDITOR', 'GESTOR'));

    CREATE POLICY pautas_leitura ON pautas FOR SELECT TO authenticated
        USING (public.pode_ver_pauta(id));

    CREATE POLICY mensagens_leitura ON pauta_mensagens FOR SELECT TO authenticated
        USING (public.pode_ver_pauta(pauta_id) AND (tipo <> 'NOTA_INTERNA' OR public.papel_atual() <> 'SECRETARIA'));

    CREATE POLICY eventos_leitura ON pauta_eventos FOR SELECT TO authenticated
        USING (public.pode_ver_pauta(pauta_id) AND (NOT interno OR public.papel_atual() <> 'SECRETARIA'));

    CREATE POLICY notificacoes_leitura ON notificacoes FOR SELECT TO authenticated
        USING (usuario_id = auth.uid());

    REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON secretarias, perfis, pautas, pauta_mensagens, pauta_eventos, notificacoes
        FROM anon, authenticated;

    -- Notificações em tempo real (Supabase Realtime respeita o RLS acima).
    IF EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'supabase_realtime') THEN
        ALTER PUBLICATION supabase_realtime ADD TABLE notificacoes;
    END IF;
END
$migracao$;
