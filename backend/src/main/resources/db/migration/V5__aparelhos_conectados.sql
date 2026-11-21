-- "Manter conectado" (pedido do Romulo em 21/11/2026: sistema de uso pessoal). O token de
-- acesso continua de 15 min; quem marca a opção ganha, além dele, um token de APARELHO de
-- 30 dias (desde o último uso) que só serve para pedir um token de acesso novo. Guarda só o
-- SHA-256 (o token em si fica no navegador). Apagar a linha = desconectar o aparelho.

CREATE TABLE aparelhos_conectados (
    id_aparelho  SERIAL PRIMARY KEY,
    usuario_id   INTEGER NOT NULL REFERENCES usuarios (id_usuario) ON DELETE CASCADE,
    token_hash   VARCHAR(64) NOT NULL,
    -- "Chrome no Android", "Safari no iPhone"... (tirado do User-Agent no login).
    descricao    VARCHAR(160) NOT NULL,
    ultimo_uso   TIMESTAMP NOT NULL,
    -- Janela deslizante: cada uso empurra para 30 dias depois.
    expira_em    TIMESTAMP NOT NULL,
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX ux_aparelhos_token ON aparelhos_conectados (token_hash);
CREATE INDEX ix_aparelhos_usuario ON aparelhos_conectados (usuario_id);
