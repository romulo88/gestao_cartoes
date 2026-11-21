-- Lançamento avulso (Pix, débito, depósito) passa a entrar no saldo na própria data, sem
-- "Paguei"/"Recebi". Os avulsos que ficaram pendentes viram efetivados no vencimento, na conta
-- escolhida ou, sem conta, na conta padrão. Sem conta padrão, ficam como estão (pendentes).
-- Meses de conta fixa (recorrente_id preenchido) continuam esperando a confirmação.

UPDATE movimentos m
   SET conta_id = c.id_conta
  FROM contas c
 WHERE m.recorrente_id IS NULL
   AND m.pago_em IS NULL
   AND m.conta_id IS NULL
   AND c.usuario_id = m.usuario_id
   AND c.padrao;

UPDATE movimentos
   SET pago_em = vencimento
 WHERE recorrente_id IS NULL
   AND pago_em IS NULL
   AND conta_id IS NOT NULL;
