-- Notificações no celular (Web Push): uma linha por navegador/aparelho inscrito.
CREATE TABLE inscricoes_push (
    id               bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id       uuid        NOT NULL REFERENCES perfis (id) ON DELETE CASCADE,
    endpoint         text        NOT NULL UNIQUE CHECK (char_length(endpoint) <= 1000),
    p256dh           text        NOT NULL CHECK (char_length(p256dh) <= 200),
    auth             text        NOT NULL CHECK (char_length(auth) <= 100),
    dispositivo      text        CHECK (char_length(dispositivo) <= 200),
    criada_em        timestamptz NOT NULL DEFAULT now(),
    ultimo_envio_em  timestamptz
);
CREATE INDEX inscricoes_push_usuario_idx ON inscricoes_push (usuario_id);

-- Segredos gerados pelo próprio servidor (ex.: par de chaves VAPID), quando não vierem do ambiente.
CREATE TABLE chaves_servidor (
    nome       text        PRIMARY KEY,
    valor      text        NOT NULL,
    criada_em  timestamptz NOT NULL DEFAULT now()
);

-- No Supabase, nenhuma das duas pode ser lida ou escrita pela API pública.
DO $migracao$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_namespace WHERE nspname = 'auth') THEN
        ALTER TABLE inscricoes_push ENABLE ROW LEVEL SECURITY;
        ALTER TABLE chaves_servidor ENABLE ROW LEVEL SECURITY;
        REVOKE ALL ON inscricoes_push, chaves_servidor FROM anon, authenticated;
    END IF;
END
$migracao$;
