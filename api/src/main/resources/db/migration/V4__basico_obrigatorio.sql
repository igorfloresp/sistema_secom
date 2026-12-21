-- Toda sugestão precisa do básico: data, local, porta-voz e telefone.
-- Porta-voz e telefone já eram NOT NULL; data e local eram exigidos só em eventos.
-- Para campanhas e serviços, "data" é quando começa a valer e "local" é a abrangência.
ALTER TABLE pautas
    ADD CONSTRAINT basico_completo CHECK (
        data_evento IS NOT NULL
        AND local IS NOT NULL AND btrim(local) <> ''
        AND btrim(porta_voz_nome) <> ''
        AND btrim(contato_telefone) <> ''
    );
