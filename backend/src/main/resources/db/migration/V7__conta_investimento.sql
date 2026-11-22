-- Novo tipo de conta: INVESTIMENTO (CDB, Tesouro, fundos). Só amplia a regra; nenhum dado muda.
-- "INVESTIMENTO" tem 12 letras e cabe no VARCHAR(12) da coluna.
ALTER TABLE contas DROP CONSTRAINT contas_tipo_check;
ALTER TABLE contas ADD CONSTRAINT contas_tipo_check
    CHECK (tipo IN ('CORRENTE', 'POUPANCA', 'DINHEIRO', 'INVESTIMENTO'));
