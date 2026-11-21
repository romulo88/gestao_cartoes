-- Orçamento familiar - Fase 1 (desenho aprovado pelo Romulo em 21/11/2026, ver HANDOFF).
-- Contas bancárias com saldo CALCULADO, receitas/despesas de conta ("movimentos"), contas
-- fixas, transferências, ajustes de saldo e pagamento de fatura. E a fatura passa a ser
-- nomeada pelo mês do VENCIMENTO.

-- ---------- Fatura pelo mês do vencimento ----------
-- Até a V3 a competência era o mês em que a fatura FECHA. Agora é o mês em que ela VENCE.
-- Só muda para cartão que vence no mês seguinte ao fechamento (vencimento <= fechamento):
-- as parcelas e a 1ª fatura das compras desses cartões andam um mês para frente.
UPDATE parcelas p
   SET competencia = (p.competencia + INTERVAL '1 month')::date
  FROM compras c JOIN cartoes ca ON ca.id_cartao = c.cartao_id
 WHERE p.compra_id = c.id_compra AND ca.dia_vencimento <= ca.dia_fechamento;

UPDATE compras c
   SET primeira_fatura = (c.primeira_fatura + INTERVAL '1 month')::date
  FROM cartoes ca
 WHERE ca.id_cartao = c.cartao_id AND ca.dia_vencimento <= ca.dia_fechamento;

-- ---------- Categorias de receita ----------
ALTER TABLE categorias ADD COLUMN tipo VARCHAR(8) NOT NULL DEFAULT 'DESPESA'
    CHECK (tipo IN ('DESPESA', 'RECEITA'));
-- Nome único POR TIPO: "Outros" existe nas duas.
DROP INDEX ux_categorias_usuario_nome;
CREATE UNIQUE INDEX ux_categorias_usuario_tipo_nome ON categorias (usuario_id, tipo, LOWER(nome));

INSERT INTO categorias (usuario_id, nome, cor, tipo)
SELECT u.id_usuario, x.nome, x.cor, 'RECEITA'
  FROM usuarios u
 CROSS JOIN (VALUES ('Salário', '#1baf7a'), ('Extra', '#2a78d6'),
                    ('Rendimentos', '#eda100'), ('Outros', '#94a3b8')) AS x (nome, cor);

-- ---------- Contas ----------
CREATE TABLE contas (
    id_conta           SERIAL PRIMARY KEY,
    usuario_id         INTEGER NOT NULL REFERENCES usuarios (id_usuario) ON DELETE CASCADE,
    nome               VARCHAR(60) NOT NULL,
    tipo               VARCHAR(12) NOT NULL CHECK (tipo IN ('CORRENTE', 'POUPANCA', 'DINHEIRO')),
    -- De quem é a conta (ex.: "Esposa"), só para filtrar. Nulo = do próprio usuário.
    titular            VARCHAR(60),
    -- Ponto de partida do saldo: o que acontecer antes dessa data não conta.
    saldo_inicial      NUMERIC(12, 2) NOT NULL DEFAULT 0,
    data_saldo_inicial DATE NOT NULL,
    padrao             BOOLEAN NOT NULL DEFAULT FALSE,
    cor                VARCHAR(7) NOT NULL DEFAULT '#2a78d6',
    ativa              BOOLEAN NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX ix_contas_usuario ON contas (usuario_id);
CREATE UNIQUE INDEX ux_contas_usuario_nome ON contas (usuario_id, LOWER(nome));
-- No máximo uma conta padrão por usuário.
CREATE UNIQUE INDEX ux_contas_padrao ON contas (usuario_id) WHERE padrao;

-- Cartão: de quem é e de qual conta a fatura costuma sair.
ALTER TABLE cartoes ADD COLUMN titular VARCHAR(60);
ALTER TABLE cartoes ADD COLUMN conta_pagamento_id INTEGER REFERENCES contas (id_conta) ON DELETE SET NULL;

-- ---------- Contas fixas (receitas/despesas que se repetem todo mês) ----------
CREATE TABLE movimentos_recorrentes (
    id_movimento_recorrente SERIAL PRIMARY KEY,
    usuario_id     INTEGER NOT NULL REFERENCES usuarios (id_usuario) ON DELETE CASCADE,
    tipo           VARCHAR(8) NOT NULL CHECK (tipo IN ('RECEITA', 'DESPESA')),
    descricao      VARCHAR(160) NOT NULL,
    categoria_id   INTEGER REFERENCES categorias (id_categoria) ON DELETE SET NULL,
    valor          NUMERIC(12, 2) NOT NULL CHECK (valor > 0),
    dia_vencimento SMALLINT NOT NULL CHECK (dia_vencimento BETWEEN 1 AND 31),
    conta_id       INTEGER REFERENCES contas (id_conta) ON DELETE SET NULL,
    -- Meses (sempre dia 1) em que vale: de inicio até fim (inclusive; nulo = sem fim).
    inicio         DATE NOT NULL CHECK (EXTRACT(DAY FROM inicio) = 1),
    fim            DATE CHECK (fim IS NULL OR (EXTRACT(DAY FROM fim) = 1 AND fim >= inicio)),
    -- Último mês (dia 1) já gerado. Cada mês é gerado UMA vez: excluir o movimento de um mês
    -- ("esse mês não veio") não faz ele voltar na geração seguinte.
    gerado_ate     DATE,
    ativa          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX ix_movimentos_recorrentes_usuario ON movimentos_recorrentes (usuario_id);

-- ---------- Movimentos (receitas e despesas de conta) ----------
CREATE TABLE movimentos (
    id_movimento   SERIAL PRIMARY KEY,
    usuario_id     INTEGER NOT NULL REFERENCES usuarios (id_usuario) ON DELETE CASCADE,
    tipo           VARCHAR(8) NOT NULL CHECK (tipo IN ('RECEITA', 'DESPESA')),
    descricao      VARCHAR(160) NOT NULL,
    categoria_id   INTEGER REFERENCES categorias (id_categoria) ON DELETE SET NULL,
    -- Valor do mês (vem da conta fixa, mas pode ser ajustado só neste mês - ex.: luz).
    valor          NUMERIC(12, 2) NOT NULL CHECK (valor > 0),
    -- Define o mês do orçamento.
    vencimento     DATE NOT NULL,
    conta_id       INTEGER REFERENCES contas (id_conta) ON DELETE SET NULL,
    -- Nulo = pendente; preenchido = pago/recebido nessa data (separada do vencimento).
    pago_em        DATE,
    recorrente_id  INTEGER REFERENCES movimentos_recorrentes (id_movimento_recorrente) ON DELETE SET NULL,
    -- Mês (dia 1) da conta fixa que gerou: impede gerar o mesmo mês duas vezes.
    mes_recorrente DATE,
    observacao     VARCHAR(500),
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- Pago precisa dizer de qual conta saiu/entrou.
    CHECK (pago_em IS NULL OR conta_id IS NOT NULL)
);
CREATE INDEX ix_movimentos_usuario_vencimento ON movimentos (usuario_id, vencimento);
CREATE INDEX ix_movimentos_conta ON movimentos (conta_id);
CREATE UNIQUE INDEX ux_movimentos_recorrente_mes ON movimentos (recorrente_id, mes_recorrente)
    WHERE recorrente_id IS NOT NULL;

-- ---------- Transferências entre contas (nem receita nem despesa) ----------
CREATE TABLE transferencias (
    id_transferencia SERIAL PRIMARY KEY,
    usuario_id       INTEGER NOT NULL REFERENCES usuarios (id_usuario) ON DELETE CASCADE,
    conta_origem_id  INTEGER NOT NULL REFERENCES contas (id_conta) ON DELETE CASCADE,
    conta_destino_id INTEGER NOT NULL REFERENCES contas (id_conta) ON DELETE CASCADE,
    valor            NUMERIC(12, 2) NOT NULL CHECK (valor > 0),
    data             DATE NOT NULL,
    descricao        VARCHAR(160),
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (conta_origem_id <> conta_destino_id)
);
CREATE INDEX ix_transferencias_usuario ON transferencias (usuario_id);

-- ---------- Ajuste de saldo ("o banco diz X") - fora do orçamento ----------
CREATE TABLE ajustes_saldo (
    id_ajuste       SERIAL PRIMARY KEY,
    usuario_id      INTEGER NOT NULL REFERENCES usuarios (id_usuario) ON DELETE CASCADE,
    conta_id        INTEGER NOT NULL REFERENCES contas (id_conta) ON DELETE CASCADE,
    data            DATE NOT NULL,
    saldo_informado NUMERIC(12, 2) NOT NULL,
    -- saldo_informado - saldo calculado no momento do ajuste. É o que entra no saldo.
    diferenca       NUMERIC(12, 2) NOT NULL,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX ix_ajustes_conta ON ajustes_saldo (conta_id);

-- ---------- Pagamento de fatura de cartão ----------
-- A fatura continua CALCULADA das parcelas; só o pagamento é gravado.
CREATE TABLE pagamentos_fatura (
    id_pagamento_fatura SERIAL PRIMARY KEY,
    usuario_id      INTEGER NOT NULL REFERENCES usuarios (id_usuario) ON DELETE CASCADE,
    cartao_id       INTEGER NOT NULL REFERENCES cartoes (id_cartao) ON DELETE CASCADE,
    competencia     DATE NOT NULL CHECK (EXTRACT(DAY FROM competencia) = 1),
    conta_id        INTEGER NOT NULL REFERENCES contas (id_conta),
    valor           NUMERIC(12, 2) NOT NULL CHECK (valor > 0),
    data_pagamento  DATE NOT NULL,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (cartao_id, competencia)
);
CREATE INDEX ix_pagamentos_fatura_conta ON pagamentos_fatura (conta_id);
