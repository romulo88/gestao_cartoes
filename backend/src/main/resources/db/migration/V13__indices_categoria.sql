-- Apagar uma categoria (ou uma conta de usuário, que apaga as categorias em cascata) faz o
-- Postgres pôr categoria_id = NULL nas compras e movimentos dela (ON DELETE SET NULL). Sem
-- índice, isso varre as tabelas INTEIRAS, de todos os usuários, uma vez por categoria: com 3 mil
-- usuários de teste, ~120 ms por categoria; uma conta com 21 categorias, ~2,5 s travando.
-- Parciais: só as linhas com categoria interessam.
CREATE INDEX ix_compras_categoria ON compras (categoria_id) WHERE categoria_id IS NOT NULL;
CREATE INDEX ix_movimentos_categoria ON movimentos (categoria_id) WHERE categoria_id IS NOT NULL;
