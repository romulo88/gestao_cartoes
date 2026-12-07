-- Despesa fixa no cartão (seguro, assinaturas...): marcada na compra ou na recorrência, aparece
-- no Orçamento em "Fixas no cartão" só para visualizar (o valor já está na fatura).
-- Tudo o que já existe começa desmarcado.
ALTER TABLE compras ADD COLUMN fixa BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE recorrencias ADD COLUMN fixa BOOLEAN NOT NULL DEFAULT FALSE;
