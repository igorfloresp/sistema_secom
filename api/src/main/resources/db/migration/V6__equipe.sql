-- Cadastro da equipe pela própria Secom (tela Equipe).
--
-- troca_senha_pendente: a pessoa entrou com uma senha provisória e precisa criar a dela.
-- desativado_em: quando o acesso foi retirado (o perfil continua, para o histórico das pautas).

ALTER TABLE perfis
    ADD COLUMN troca_senha_pendente boolean     NOT NULL DEFAULT false,
    ADD COLUMN desativado_em        timestamptz;

-- E-mail é a chave de login: a comparação não pode depender de maiúsculas.
CREATE UNIQUE INDEX perfis_email_minusculo ON perfis (lower(email));
