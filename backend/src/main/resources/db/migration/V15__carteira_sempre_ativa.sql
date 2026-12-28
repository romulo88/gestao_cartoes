-- A Carteira passou a ser obrigatória (ContaService.unicaCarteira): todo usuário tem ao menos uma
-- conta DINHEIRO ativa. Acerta quem a desativou ou excluiu enquanto isso ainda era permitido, e
-- quem ficou fora da V14 por já usar o nome "Carteira" em outra conta.
UPDATE contas SET ativa = TRUE, updated_at = now()
 WHERE id_conta IN (SELECT MIN(c.id_conta) FROM contas c
                     WHERE c.tipo = 'DINHEIRO'
                     GROUP BY c.usuario_id
                    HAVING NOT BOOL_OR(c.ativa));

INSERT INTO contas (usuario_id, nome, tipo, saldo_inicial, data_saldo_inicial, padrao, cor, ativa)
SELECT u.id_usuario,
       CASE WHEN EXISTS (SELECT 1 FROM contas c WHERE c.usuario_id = u.id_usuario AND LOWER(c.nome) = 'carteira')
            THEN 'Carteira (dinheiro em espécie)' ELSE 'Carteira' END,
       'DINHEIRO', 0, (now() AT TIME ZONE 'America/Sao_Paulo')::date, FALSE, '#1baf7a', TRUE
  FROM usuarios u
 WHERE NOT EXISTS (SELECT 1 FROM contas c WHERE c.usuario_id = u.id_usuario AND c.tipo = 'DINHEIRO');
