-- Confirmação do e-mail no cadastro (pedido do Romulo em 10/12/2026): conta nova só entra
-- depois de clicar no link enviado por e-mail. As contas que já existem ficam confirmadas.
ALTER TABLE usuarios ADD COLUMN email_confirmado_em TIMESTAMP;
UPDATE usuarios SET email_confirmado_em = created_at;

-- Links de confirmação: só o SHA-256 do token (o token vai no link). Vale 24 h, uma vez só.
CREATE TABLE confirmacoes_email (
    id_confirmacao SERIAL PRIMARY KEY,
    usuario_id     INTEGER NOT NULL REFERENCES usuarios (id_usuario) ON DELETE CASCADE,
    token_hash     VARCHAR(64) NOT NULL,
    expira_em      TIMESTAMP NOT NULL,
    usado_em       TIMESTAMP,
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX ux_confirmacoes_token ON confirmacoes_email (token_hash);
CREATE INDEX ix_confirmacoes_usuario ON confirmacoes_email (usuario_id, created_at);
