-- "Esqueci minha senha" (pedido do Romulo em 09/12/2026): link por e-mail para criar uma
-- senha nova. Guarda só o SHA-256 do token (o token vai no link). Vale 30 min e uma vez só.
CREATE TABLE redefinicoes_senha (
    id_redefinicao SERIAL PRIMARY KEY,
    usuario_id     INTEGER NOT NULL REFERENCES usuarios (id_usuario) ON DELETE CASCADE,
    token_hash     VARCHAR(64) NOT NULL,
    expira_em      TIMESTAMP NOT NULL,
    usado_em       TIMESTAMP,
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX ux_redefinicoes_token ON redefinicoes_senha (token_hash);
CREATE INDEX ix_redefinicoes_usuario ON redefinicoes_senha (usuario_id, created_at);
