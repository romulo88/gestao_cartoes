-- Todo mundo tem algum dinheiro em espécie: cria a conta "Carteira" (saldo zero, a partir de
-- hoje) para quem ainda não tem uma conta do tipo DINHEIRO. Conta nova já nasce com ela
-- (ContaService.criarCarteira). Quem já usa o nome "Carteira" em outra conta fica como está.
INSERT INTO contas (usuario_id, nome, tipo, saldo_inicial, data_saldo_inicial, padrao, cor, ativa)
SELECT u.id_usuario, 'Carteira', 'DINHEIRO', 0, (now() AT TIME ZONE 'America/Sao_Paulo')::date, FALSE, '#1baf7a', TRUE
  FROM usuarios u
 WHERE NOT EXISTS (SELECT 1 FROM contas c
                    WHERE c.usuario_id = u.id_usuario
                      AND (c.tipo = 'DINHEIRO' OR LOWER(c.nome) = 'carteira'));
