-- Callback do Flyway: roda depois das migrações, a cada subida (é idempotente).
--
-- No Supabase, o histórico do Flyway fica no schema public e seria legível pela API
-- REST. Alterar essa tabela DENTRO de uma migração trava: o Flyway a mantém bloqueada
-- em outra conexão enquanto migra. Por isso a proteção fica aqui, com limite de espera.
DO $protecao$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_namespace WHERE nspname = 'auth') THEN
        RETURN;
    END IF;
    SET LOCAL lock_timeout = '5s';
    ALTER TABLE public.flyway_schema_history ENABLE ROW LEVEL SECURITY;
    REVOKE ALL ON public.flyway_schema_history FROM anon, authenticated;
EXCEPTION
    WHEN lock_not_available THEN
        RAISE WARNING 'Histórico do Flyway não protegido nesta subida (tabela ocupada); será na próxima.';
END
$protecao$;
