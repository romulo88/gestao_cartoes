-- Índices para as consultas mais frequentes (revisão de 07/12). Só acrescenta índices.

-- Saldo de cada conta (ContaRepository.saldos) e extrato: transferências por conta e data.
-- Antes só havia ix_transferencias_usuario, então cada conta varria todas as transferências.
CREATE INDEX ix_transferencias_origem_data ON transferencias (conta_origem_id, data);
CREATE INDEX ix_transferencias_destino_data ON transferencias (conta_destino_id, data);

-- Totais da fatura e fixas no cartão: parcelas da compra numa competência.
CREATE INDEX ix_parcelas_compra_competencia ON parcelas (compra_id, competencia);

-- Pagamentos de fatura do usuário por competência (Orçamento).
CREATE INDEX ix_pagamentos_fatura_usuario_competencia ON pagamentos_fatura (usuario_id, competencia);
