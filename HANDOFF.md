# Handoff - Sistema de controle de cartões

> Aponte para este arquivo no início de uma conversa futura para retomar o projeto.

## O que é

SaaS da Romtech para controlar gastos de cartão de crédito: cada usuário cadastra os
próprios cartões (dia de fechamento/vencimento/limite), lança compras (à vista ou
parceladas) e vê em qual fatura cai cada parcela, o limite comprometido e o gasto por
categoria. Substitui a planilha `parcelas_por_mes` + dashboard Apps Script (decisão do
Romulo: recadastrar tudo no sistema novo, sem importar a planilha).

## Decisões

- **Mesma stack e padrões do Commander** (Next 16 / Spring Boot 3.3 / Postgres / Flyway
  `validate` / JWT / proxy `/api` no Next / deploy por GHCR + SSH).
- **Multiusuário desde o início**, autocadastro aberto, login por e-mail. Sem papéis.
- **Competência = mês em que a fatura fecha**; compra no dia do fechamento já vai para a
  próxima. Fechamento antecipado por fim de semana/feriado é ajuste manual por compra
  (campo `primeiraFatura`), como o Romulo já fazia na planilha.
- Cada compra **grava** suas parcelas (tabela `parcelas`), não recalcula na leitura.
- O sistema **não registra pagamento** de fatura: "Aberta / Fechada / Venceu" é só calendário.
- ~~Sessão em `localStorage` (uso pessoal), token de 7 dias~~ → desde a v10 (21/11): mesmo
  controle do condomínio - `sessionStorage` + 15 min de inatividade (ver v10 abaixo).
- Produção em `romtechsolucoes.com.br/minhasfinancas` (basePath do Next, mesmo domínio do Commander; dez/2026 - antes planejado como `cartoes.romtechsolucoes.com.br`), projeto Compose separado (`/opt/cartoes`).
- Portas locais 5433/8081/3001 para coexistir com o Commander.

## Estado (v1)

- Backend: auth, cartões, categorias (10 padrão na conta nova, com limite mensal opcional),
  compras com parcelas, previsão de fatura, faturas do mês, painel.
- Frontend: login, criar conta, painel (totais, limite por cartão, barras mês a mês com
  projeção, categorias com limite), lançamentos (filtros + paginação + editar/excluir),
  faturas por cartão, cartões, categorias, minha conta (trocar senha). PWA básico.
- Testes: `RegraFaturaTest` (regra de fatura e divisão de parcelas).

## Verificado (18/11)

- Backend compilou e subiu de primeira na máquina do Romulo; Flyway aplicou a V1 e o
  Hibernate validou as entidades.
- Rodando local: Postgres 5433, API 8081, frontend 3001 (3000/8080/5432 são do Commander).
- Banco acessível no DBeaver (localhost:5433, cartoes_gestao, cartoes/cartoes).

## v2 - sugestão de categoria (18/11, pedido do Romulo)

- Ao digitar a descrição, a categoria é sugerida: histórico do usuário → palavras-chave
  padrão → "Outros" (ver README, "Sugestão de categoria"). Sem tela de palavras-chave
  (decisão do Romulo). Escolha manual nunca é sobrescrita.
- `GET /api/categorias/sugestao?descricao=`; lógica em `RegraSugestao` + `RegraSugestaoTest`.
- ✅ Validado em 19/11: `mvn test` 12/12; endpoint no backend real conferido nos 3 caminhos
  (palavra-chave, "Outros", histórico - escolha manual passa a valer, sem diferenciar
  maiúsculas), descrição vazia → `categoria: null`, sem token → 401.
- Também: removido o "Using generated security password" do log (exclude de
  `UserDetailsServiceAutoConfiguration`) e `npm run dev` já sobe na 3001.

## Próximos passos sugeridos

- ~~Esqueci minha senha~~ (feito na v32).
- Marcar fatura como paga e conciliar com o valor do banco.
- Resumo por e-mail (o que a rotina noturna da planilha fazia).
- Importar CSV/OFX da fatura do banco.

## v3 - fatura atual (18/11, achado do Romulo)

- Painel e Faturas abriam no mês do calendário (nov) mesmo com as faturas de nov já
  fechadas (cartões que fecham dia 3 e 5). Agora abrem na **fatura em aberto** -
  `GET /api/faturas/atual` = a mais antiga ainda aberta entre os cartões ativos. Botão "Atual"
  no seletor de mês volta para ela.
- Limite comprometido, "faltam N parcelas" e o filtro "só com parcelas a vencer" contam a
  partir da **primeira fatura não vencida de cada cartão** (`RegraFatura.primeiraNaoVencida`;
  sem registro de pagamento, vencida = paga).
- Decidido (19/11, Romulo): a fatura continua nomeada pelo mês do **FECHAMENTO**, não do
  vencimento como nos apps dos bancos. Não reabrir.

## v4 - lançamentos recorrentes (19/11, pedido do Romulo)

- Assinaturas e anuidades: tela **Recorrentes**, `/api/recorrencias`, migration `V2__recorrencias.sql`
  (tabela `recorrencias` + `compras.recorrencia_id`). Regras no README, "Lançamentos recorrentes".
- Decisões (tomadas por mim, sem pergunta - revisar se o Romulo discordar): a recorrência gera
  compra de verdade **no dia da cobrança** (não antecipa); cobranças futuras só como previsão
  listrada no gráfico do painel, **fora** do total e do limite; editar não mexe nas já geradas;
  excluir mantém as compras; mensal ou anual, com parcelas por cobrança.
- Geração ao subir + cron 00:05 (`@EnableScheduling`) + na hora ao salvar.
- Verificado: `mvn test` 18/18; API real (retroativo, dia 31, anual 12x, previsão do painel,
  409 ao excluir cartão, validação de data de fim); tela no navegador (desktop e celular),
  frontend Docker reconstruído.
- ⚠️ Rodando `mvn spring-boot:run` pela sandbox do Claude o Tomcat não sobe ("Unable to
  establish loopback connection") - é a sandbox, não o código. Subir num terminal normal.
- Contas de teste no banco local: e-mails `teste.*@exemplo.test` (podem ser apagadas).
- Tela de **Faturas** também mostra os recorrentes previstos (linhas listradas, "+ R$ X
  previsto" ao lado do total, fora dele). Mesma conta do painel (`RegraRecorrencia.previstas`,
  com testes). `mvn test` 20/20; conferido na API e no navegador (desktop e celular).
- Celular: na tabela de faturas a coluna Parcela some e vira uma linha pequena embaixo da
  descrição ("parcela 3/10", "previsto · parcela 1/12"); antes a descrição cortava o nome.

## v5 - hint por categoria no painel (19/11, pedido do Romulo)

- Passar o mouse numa categoria do painel mostra os gastos dela naquela fatura (todos os
  cartões): data, descrição, parcela, valor, maiores primeiro; até 8 itens + "N outros" e o
  total. No celular, um toque abre e outro fecha (hover só reage a `pointerType === "mouse"`).
- Sem mudança no backend: o painel busca também `/api/faturas?mes=` e agrupa no frontend
  (`agruparPorCategoria` em `components/graficos.tsx`). Recorrentes previstos não entram no
  hint (a barra da categoria também é só do que já foi lançado).

## v6 - compartilhar painel por link (19/11, pedido do Romulo: "para a esposa ver")

- Minha conta → Compartilhar painel: cria links com nome, lista (criado / último acesso),
  revoga. Página pública `/ver#<token>`: painel inteiro (com hint e troca de mês), sem
  login, sem menu, "Somente leitura". Migration `V3__compartilhamentos.sql`. Ver README.
- Decisões (minhas, sem pergunta): token depois do `#` + header (fora de logs); banco guarda
  só SHA-256 → link mostrado uma vez só; sem data de expiração (revogar quando quiser);
  mostra só o painel (sem Lançamentos/Faturas/Recorrentes); até 20 links.
- Painel extraído para `components/painel-visao.tsx` (usado pelo painel e pelo `/ver`).
- Verificado: `mvn test` 23/23 (+ `TokenCompartilhamentoTest`); API (404 sem token/token
  errado/revogado, token do link não abre API privada, POST no público = 405, banco só com
  hash); navegador (criar link, abrir sem sessão, hint, troca de mês, celular, revogar →
  mensagem de link inválido, meta noindex/no-referrer).
- Produção: nada extra de infra (o proxy `/api` do Next repassa o header). Só fazer o deploy.

## v7 - criar categoria direto no lançamento (19/11, pedido do Romulo)

- No formulário de compra e no de recorrência, o select de categoria tem "+ Nova categoria…"
  no fim: abre um campo ali mesmo, cria (cor = próxima livre da paleta, sem limite mensal) e
  já deixa selecionada. Enter cria a categoria (não envia a compra); Esc cancela. Nome
  repetido mostra o erro do backend ("Você já tem uma categoria com esse nome").
- Componente `components/seletor-categoria.tsx`; as telas recarregam a lista
  (`useDadosBase().recarregar`) para os filtros e os outros formulários verem a nova.
- Só frontend. Conferido no navegador (lançamento e recorrência).

## v8 - categorias por cartão em rosca (19/11, pedido do Romulo: "gráfico pizza")

- Painel ganhou a seção "Categorias por cartão": uma rosca por cartão com gasto na fatura do
  mês escolhido (total no miolo; hover/toque numa fatia ou na legenda mostra valor e %).
  Até 6 fatias: a partir da 6ª categoria, as menores viram "Outras (N)". Cor = cor da
  categoria; "Sem categoria" cinza.
- Só frontend: `RoscasPorCartao` em `components/graficos.tsx`, alimentada pelas faturas do
  mês que o painel já buscava (o `PainelVisao` agora recebe `faturas` e deriva o hint daí).
  Aparece também no link compartilhado (`/ver`).
- Conferido no navegador: desktop (legenda ao lado) e celular (legenda embaixo, sem cortar).

## Próxima etapa: orçamento familiar (conversa de 20-21/11)

Decisões do Romulo:
- Continua **só o usuário logado** (sem "espaço da família"). Despesas da esposa = contas e
  cartões cadastrados para isso; campo opcional **titular** em contas/cartões para filtrar.
- Quer acompanhar o **saldo das contas bancárias**, com uma **conta padrão** pré-selecionada
  (débitos/Pix) e combo para trocar a conta em cada pagamento.
- Todo extra entra como **receita** (avulsa). Depois quer controlar **investimentos**.

Desenho proposto (Fase 1):
1. **Contas**: tipo (corrente, poupança, dinheiro; depois investimento), saldo inicial com
   data, padrão, titular, cor. Saldo é CALCULADO: inicial + recebidos - pagos +/- transferências.
   **Ajuste de saldo** ("o banco diz X") lança a diferença.
2. **Transferências** entre contas - não são receita nem despesa (aporte em investimento
   será transferência, para não distorcer o orçamento).
3. **Receitas e despesas recorrentes** (cadastra uma vez: valor, dia; gera todo mês; valor
   ajustável no mês, ex.: luz) + **avulsas** (Pix/débito já nascem pagos).
4. **"Paguei"/"Recebi"** com conta (padrão pré-selecionada) e data do pagamento (separada do
   vencimento).
5. **Fatura do cartão vira despesa** no mês do VENCIMENTO, paga a partir de uma conta. Junto:
   mudar a convenção de nome da fatura para o **mês do vencimento** (hoje é do fechamento).
6. **Sem dupla contagem**: saldo/orçamento usa a FATURA (caixa); análise por categoria usa as
   COMPRAS. Categorias únicas para cartão e despesas; categorias de receita separadas
   (Salário, Extra, Rendimentos, Outros).
7. **Tela do mês**: receitas, despesas e faturas - previsto x realizado; saldo de hoje e
   saldo previsto no fim do mês; o que vence nos próximos dias / atrasado.
8. **Extrato por conta** com saldo linha a linha.

Fase 2: meta mensal por categoria (cartão + despesas) e projeção dos próximos meses.
Fase 3: importação de extrato (OFX). Investimentos: fase própria.

**Próximo passo combinado**: antes de codar (migração V2), apresentar ao Romulo o desenho
das tabelas novas e um esboço da tela do mês, e esperar o OK.

### Tabelas da Fase 1 - APROVADAS pelo Romulo em 21/11 (migração será a **V4**)

- `contas`: nome, tipo (CORRENTE/POUPANCA/DINHEIRO; INVESTIMENTO depois), titular opcional,
  saldo_inicial + data_saldo_inicial, padrao (no máx. uma por usuário - índice único
  parcial), cor, ativa. Saldo CALCULADO: inicial + recebidos - pagos - faturas pagas
  +/- transferências + ajustes.
- `movimentos` (receitas/despesas de conta; "movimentos" para não confundir com a tela
  Lançamentos do cartão): tipo RECEITA/DESPESA, descricao, categoria_id, valor (ajustável no
  mês), vencimento (define o mês), conta_id (padrão pré-selecionada), pago_em (nulo =
  pendente), recorrente_id. Único (recorrente_id, mês). Pix/débito avulso nasce com pago_em.
- `movimentos_recorrentes`: tipo, descricao, categoria_id, valor, dia_vencimento, conta_id,
  inicio (mês), fim, ativa. Gera o movimento PENDENTE do mês atual e do seguinte.
- `transferencias`: conta_origem_id <> conta_destino_id, valor, data, descricao.
- `ajustes_saldo`: conta_id, data, saldo_informado, diferenca (fora do orçamento).
- `pagamentos_fatura`: cartao_id, competencia, conta_id, valor, data_pagamento; único
  (cartao_id, competencia). Fatura continua calculada das parcelas.
- `cartoes`: + titular, + conta_pagamento_id. `categorias`: + tipo (DESPESA/RECEITA), nome
  único por tipo; seed de receita (Salário, Extra, Rendimentos, Outros) para todos.
- Fatura passa a ser nomeada pelo mês do VENCIMENTO (substitui a decisão de 19/11): a V4
  move +1 mês as parcelas/primeira_fatura dos cartões que vencem no mês seguinte ao
  fechamento; RegraFatura e testes mudam junto.

Esboço da tela do mês aprovado pelo Romulo em 21/11 ("pode codar").

## v9 - orçamento familiar, Fase 1 IMPLEMENTADA (21/11)

- Backend: `conta/` (contas, saldo calculado em SQL, extrato, ajuste, transferência),
  `movimento/` (receitas/despesas de conta + contas fixas e o gerador), `orcamento/` (tela do
  mês, pagamento de fatura, `RegraOrcamento`). Migration `V4__orcamento.sql` (+ coluna
  `gerado_ate` nas contas fixas - cada mês gerado uma vez só, excluir não faz voltar).
  RegraFatura reescrita para o mês do VENCIMENTO. Detalhes no README, "Orçamento".
- Frontend: telas Orçamento, Contas, Extrato (`/extrato?conta=`), Contas fixas; Categorias
  separada em Despesas/Receitas; cartão ganhou titular e conta de pagamento; seletor de
  categoria filtra por tipo.
- Verificado: `mvn test` 29/29 (RegraFaturaTest reescrito, RegraOrcamentoTest novo); API
  ponta a ponta na conta de teste (saldos, previsto, atrasados, extrato, transferência,
  ajuste, conta fixa: excluir mês/editar/pausar, pagar e desfazer fatura, validações);
  navegador desktop e celular (Paguei, despesa com "Repetir todo mês", contas, extrato).
- Banco local: V4 aplicada em 21/11. Backup antes: `C:\Users\Romulo Andrade\Claude\
  cartoes-gestao-backups\cartoes_gestao-antes-V4-20261121-1202.sql`. Nenhum cartão local
  vence no mês seguinte ao fechamento, então nenhuma parcela local mudou de mês.
- ⚠️ Produção: a V4 MOVE +1 mês as parcelas dos cartões com vencimento <= fechamento. Fazer
  backup do banco da VPS antes do deploy.
- Ao começar a usar: cadastrar as contas com a data do saldo inicial = hoje (o que venceu
  antes não vira "atrasado").
- Em aberto: no celular, descrições longas ainda cortam um pouco na tela do mês; Fase 2
  (meta por categoria + projeção) e Fase 3 (OFX) conforme o plano acima.

## v10 - controle de sessão igual ao condomínio (21/11, pedido do Romulo)

Portado do condomínio-gestao (v199), menos a senha por conversa privada (não existe aqui):
- **15 min de INATIVIDADE**: `jwt.expiracao-ms` 7 dias → 15 min (900000). Enquanto a pessoa
  usa a tela, `useRenovacaoSessao` (no `AppShell`) renova via `POST /api/auth/renovar`, no
  máximo a cada 3 min, só com atividade real (clique, tecla, toque, mouse, rolagem) -
  chamadas automáticas não renovam. Prazo efetivo: 12 a 15 min. Aba em segundo plano
  confere ao voltar (`visibilitychange`).
- **Fechar o navegador encerra a sessão**: `sessionStorage` em vez de `localStorage`; a sessão
  antiga em `localStorage` é apagada ao carregar (`limparSessaoLegada`). Consequência:
  abrir em aba nova ou reabrir o app (PWA) no celular pede login de novo.
- **Token estável x token do servidor** (mesma armadilha do condomínio): `Sessao.token` é o do
  LOGIN e não muda (telas dependem de `[sessao]`); o token que vai ao servidor fica em
  `cartoes:token` com `obtidoEm` (relógio local) e `chamar` em `api.ts` usa `tokenAtual`.
- Token recusado pelo servidor (401) → sessão apagada → login (já existia).
- "Manter conectado": não existia no cartões, nada a remover. Link compartilhado (`/ver`)
  não usa sessão e não muda.
- Verificado: token do login com 15 min; `/renovar` devolve token novo; adulterado/sem token
  401. No navegador: sessão legada apagada; login grava só em `sessionStorage`; renovação
  troca o token do servidor sem mexer em `Sessao.token`; 16 min sem renovar → login; token
  adulterado → login na próxima chamada; `/ver` independente.
- Limite (igual ao condomínio): o servidor não revoga token antes de vencer ("Sair" só
  apaga no navegador); 15 min limita o estrago de um token vazado.

## v11 - "Manter conectado" (21/11, pedido do Romulo: "uso pessoal, não corporativo")

- Caixa no login, **desmarcada por padrão**: sem ela, vale o controle da v10 (sessionStorage,
  15 min de inatividade). Com ela: sessão em `localStorage` + **token de aparelho de 30 dias**
  (janela deslizante desde o último uso), registrado em `aparelhos_conectados` (V5, só o
  SHA-256, mesmo gerador dos links de compartilhamento). O token de acesso CONTINUA de 15 min;
  vencido, o app troca o de aparelho por um novo sem pedir senha (`renovarPeloAparelho` em
  `api.ts`: no hook de renovação e no 401 de qualquer chamada, que é repetida uma vez; uma
  troca por vez). Sem rede não desloga; aparelho recusado, desloga.
- "Sair" apaga o aparelho no servidor; Minha conta ganhou "Aparelhos conectados" (descrição
  tirada do User-Agent, "este aparelho", desconectar um ou todos); trocar a senha desconecta
  todos. Máx. 20 por usuário (o mais antigo sai). Faxina diária dos vencidos (03:30).
- Bug achado no teste e corrigido: o 401 do aparelho vencido desfazia (rollback) o delete do
  registro - `noRollbackFor = UnauthorizedException` em `AparelhoService.usar`.
- Verificado: `mvn test` 30/30 (+ `RegraAparelhoTest`); API (login normal sem aparelho; com
  "manter", banco só com hash e 30 dias; renovar OK; token de aparelho não vale como JWT;
  falso/sair/vencido/troca de senha → 401); navegador (caixa desmarcada; login marcado grava só
  em localStorage; app reaberto com token vencido e recusado segue no painel com token novo;
  lista com "este aparelho"; Sair limpa o navegador e o servidor).
- Risco aceito: com a opção marcada, quem desbloquear o aparelho vê os gastos (só ver - o
  sistema não movimenta dinheiro); token de aparelho em localStorage. Mitigação: desconectar
  pela lista, troca de senha.

## v12 - novo nome e tela de login (21/11, pedido do Romulo)

- Produto renomeado para **Romtech Orçamento** (escolha do Romulo entre Finanças/Orçamento/
  manter): `NOME_PRODUTO` em `lib/marca.ts` (login, topo, aba, link compartilhado), PWA
  `short_name` "Orçamento", descrição do site. Ícone da marca virou uma carteira
  (`IconeMarca`, no lugar de `IconeCartao`).
- Login/cadastro (`AuthLayout`): painel lateral com "O dinheiro da casa, num lugar só." e três
  destaques (orçamento do mês, saldo das contas, cartões sem surpresa); embaixo da marca, uma
  linha "Contas, orçamento do mês e cartões de crédito" (aparece também no celular, onde o
  painel lateral some).
- NÃO mudou: pasta `cartoes-gestao`, repositórios `gestao_cartoes*`, domínio
  `cartoes.romtechsolucoes.com.br`, chaves `cartoes:*` do storage (mudar desconectaria todo mundo).
- Quem já instalou o app no celular pode precisar reinstalar para o ícone/nome novos.
- Nota técnica: fechar o `next dev` no meio de uma escrita corrompeu `.next/dev/types`
  (tsc acusou erro em arquivo gerado); resolvido apagando a pasta e rodando `npx next typegen`.
- **Atualização (mesmo dia):** o Romulo trocou o nome para **Minhas finanças** (sem "Romtech"
  no nome; o rodapé do login segue com "Romtech Soluções"). PWA `short_name` também
  "Minhas finanças".

## v13 - painel: saldos no topo, sem "limite livre", "Últimos 7 dias" (21/11, pedido do Romulo)

- Topo do painel: "Saldo nas contas hoje" (total das contas ativas) + uma pílula por conta
  com o saldo, levando ao extrato. Sem contas: link para cadastrar.
- Saiu o cartão "Limite livre (todos os cartões)" - não é relevante no painel (pedido). A
  barra de limite DENTRO de cada cartão continua (não foi pedido tirar).
- Nova seção "Últimos 7 dias" (hoje e os 6 anteriores), agrupada por dia (Hoje/Ontem/"qui,
  19/11"), com "saiu X · entrou Y" e "Ver tudo" a partir de 10 itens. Backend
  `GET /api/dashboard/recentes?dias=` (`AtividadeService`): compras pela data da compra,
  receitas/despesas PAGAS pela data do pagamento, faturas pagas, transferências. Pendentes e
  ajustes de saldo ficam de fora.
- O link compartilhado (`/ver`) NÃO mostra saldos nem os últimos 7 dias (o `PainelVisao` só
  mostra essas seções quando recebe `contas`/`recentes`) - ampliar é decisão do Romulo.
- Verificado: endpoint na conta de teste (itens/ordem/limites de dias, 401 sem login);
  navegador desktop e celular (sem estouro de largura).

## v14 - avulso entra na hora, sem "Recebi"/"Paguei" (21/11, pedido do Romulo)

- Achado do Romulo: lançou R$ 40 de receita e o saldo não subiu (ficou pendente esperando o
  "Recebi"). Decisão dele: Pix, débito, receitas e transferências acontecem na hora na vida
  real - o clique a mais não faz sentido.
- Agora a receita/despesa **avulsa** é efetivada na própria data (`MovimentoService.aplicar`
  grava `pago_em = vencimento`; o formulário chama o campo de "Data", sem a caixa "Já
  recebi"). Data futura = **agendado** (chip azul "◷ Agendado 26/11"): entra no saldo no dia
  (a consulta de saldo já corta em `:ate`), conta no saldo previsto do fim do mês e fica fora
  do realizado até lá. Avulso exige conta (padrão pré-selecionada). Desfazer pagamento de
  avulso → 400 (editar ou excluir).
- Decisão minha, sem pergunta (revisar se discordar): os meses de **conta fixa** (salário,
  luz, aluguel) continuam pendentes com "Recebi"/"Paguei" - são previsão; valor e data reais
  podem mudar. Transferências já eram instantâneas.
- Migration `V6__avulsos_efetivados.sql`: avulsos pendentes viram efetivados no vencimento
  (sem conta → conta padrão; sem conta padrão, ficam). Local: V6 aplicada, 0 linhas afetadas
  (backup antes em `cartoes-gestao-backups\cartoes_gestao-antes-V6-*.sql`).
- Verificado: `mvn test` OK; API (avulso hoje → saldo sobe na hora; futuro → saldo de hoje não
  muda, previsto do fim do mês sim; conta fixa pendente; sem conta → 400; desfazer → 400;
  editar mantém efetivado); navegador desktop e celular.

## v15 - máscara nos campos de valor (21/11, pedido do Romulo)

- Todos os campos de dinheiro (compra, recorrente, receita/despesa, conta fixa, pagar,
  transferir, saldo inicial, ajuste de saldo, limite do cartão e da categoria) usam
  `InputValor` (`components/ui.tsx`): máscara "da direita para a esquerda" como nos apps de
  banco (digita só números: "2500" → "25,00", "123456" → "1.234,56"), "R$" fixo na frente,
  teclado numérico no celular (`inputMode="numeric"`), no máx. 12 dígitos.
- Saldo inicial e ajuste de saldo podem ser negativos: botão +/− no campo (o teclado numérico
  do celular não tem "-"); digitar "-" também troca o sinal.
- O valor continua texto ("1.234,56") lido por `lerValor`; `valorParaInput` passou a devolver
  o mesmo formato da máscara (`mascararValor` em `lib/format.ts`).
- Verificado no navegador (desktop e celular): digitação, apagar, "-" ignorado onde não cabe,
  saldo inicial negativo salvo e somado certo.

## v16 - ações de lançamento no painel (21/11, pedido do Romulo: "reduz cliques")

- Painel ganhou uma linha de botões logo abaixo do título: **+ Compra no cartão** (era o
  "+ Nova compra" do topo), **+ Receita**, **+ Despesa**, **⇄ Transferir** - os mesmos
  formulários do Orçamento (`FormMovimento`, `ModalTransferir`), data sugerida no mês atual.
  Ao salvar, o painel recarrega (saldos e últimos 7 dias). No celular fica 2x2 e o primeiro
  vira só "+ Compra". O seletor de mês continua no título.
- Só frontend. Verificado no navegador: receita pelo painel subiu o saldo na hora; celular sem
  estouro de largura; transferir abre o modal.
- **Revisto no mesmo dia (Romulo)**: botões por FORMA de pagamento - **+ Cartão** (compra),
  **+ Débito/Pix** (despesa avulsa, sai da conta na hora), **+ Despesa mensal** (vira conta
  fixa: aluguel, escola; cada mês pendente até o "Paguei" no Orçamento), **+ Receita**,
  **⇄ Transferir**. `FormMovimento` ganhou `modo` ("debito" | "mensal"): título próprio, sem a
  caixa "Repetir todo mês". Receita mantida por decisão minha (ele não citou; sem ela o
  painel perdia o atalho). Verificado: débito 15 → 5 na hora; mensal não mexe no saldo e
  aparece com "Paguei" no Orçamento; celular 2x2 + Transferir na largura toda. Receita
  confirmada pelo Romulo ("Manter").

## v17 - faturas: mais recente primeiro (22/11, pedido do Romulo)

- Tela de Faturas lista os lançamentos da data mais recente para a mais antiga
  (`ParcelaRepository.daFatura` → `order by dataCompra desc, id desc`). Os recorrentes previstos
  (cobranças futuras, listradas) também em ordem decrescente e agora vêm NO TOPO da tabela.
  Painel/`/ver` reagrupam as faturas por conta própria - nada muda lá.
- Verificado: `mvn test` OK; API e tela (20/11, 10/11, 03/11) num cartão de teste.

## v18 - card "Despesas mensais" no painel (22/11, pedido do Romulo)

- Abaixo dos saldos: total das despesas mensais (meses das contas fixas de DESPESA) do mês do
  calendário, "N conta(s) · pago X · falta Y (n)", atrasadas em vermelho e barra de progresso
  do pago. O card inteiro é link para **Contas fixas** (`/contas-fixas`).
- Só frontend: o painel chama `GET /api/orcamento?mes=<mês atual>` e filtra `despesas` com
  `recorrenteId`. Fica fora do link compartilhado (`/ver`), como saldos e últimos 7 dias.
- Verificado no navegador (desktop e celular): total, atrasada, clique leva a Contas fixas.
- Ajuste (Romulo, mesmo dia): com TODAS as despesas mensais do mês atual pagas, o card mostra
  o **mês seguinte**, com o selo "nov/26 tudo pago ✓". Verificado pagando a conta de teste.

## v19 - card "Já devo em <mês seguinte>" no painel (22/11, pedido do Romulo)

- Objetivo dele: ver tudo o que já deve no mês seguinte para mudar a rota de gastos no atual.
- Card ao lado do de despesas mensais: total = despesas do mês seguinte (contas fixas +
  agendadas) + faturas que vencem nele; "despesas X · faturas Y"; "Receitas previstas Z ·
  sobram/faltam W"; aviso em âmbar quando há fatura ainda aberta ("pode crescer com as compras
  de agora"). Clique → Orçamento aberto no mês seguinte (`/orcamento?mes=`).
- O painel busca `GET /api/orcamento` do mês atual e do seguinte (`Promise.all`); o seguinte
  alimenta os dois cards. Fora do link compartilhado.
- Bug achado no teste e corrigido: `?mes=` lido de `window.location` vinha com a URL ANTERIOR
  numa navegação pelo `Link` (a página desenha antes da URL mudar). Orçamento e Faturas agora
  usam `useSearchParams` dentro de `<Suspense>` (exigido pelo build). `next build` OK.
- Verificado no navegador (desktop e celular): total bate com "Despesas + faturas" do
  Orçamento do mês seguinte; clique abre dez/26; `/orcamento` sem parâmetro abre o mês atual.

## v20 - conta tipo Investimento e saldos separados no painel (22/11, pedido do Romulo)

- Novo tipo de conta **INVESTIMENTO** (`TipoConta`, `NOME_TIPO_CONTA`). Migration
  `V7__conta_investimento.sql`: só troca o CHECK `contas_tipo_check` (cabe no VARCHAR(12)),
  nenhum dado muda. Aporte/resgate = transferência (fora do orçamento).
- Painel: "**Saldo nas contas correntes hoje**" = contas do dia a dia (CORRENTE + DINHEIRO,
  `TIPOS_DIA_A_DIA` em `lib/api.ts`; Dinheiro junto foi o combinado com o Romulo); embaixo,
  "**Demais contas:** total" com as pílulas de Poupança e Investimento.
- **Decidido (Romulo, mesmo dia): o Orçamento usa só as contas correntes.** `saldoHoje` e
  `saldoPrevistoFimMes` (`OrcamentoService`) somam só `TipoConta.diaADia()` (CORRENTE +
  DINHEIRO); pendente marcado para conta de poupança/investimento não entra no previsto;
  faturas sem pagamento continuam entrando (saem da conta de pagamento, em geral corrente).
  Tela: "Saldo nas contas correntes", pílulas só das correntes. A lista `contas` da resposta
  continua com todas (Pagar/Transferir podem usar poupança). Verificado: saldo da conta de
  teste 1.035 → 35 (CDB fora); previsto nov 5, dez -45 conferidos à mão.
- Local: V7 aplicada; backup antes em `cartoes-gestao-backups\cartoes_gestao-antes-V7-*.sql`.
  O Romulo precisa trocar o tipo do "Itaú CDB" para Investimento na tela Contas.
- Verificado: `mvn test` OK; API aceita INVESTIMENTO; navegador desktop e celular
  (correntes -15 + 50 = 35; demais 1.000).

## v21 - despesas fixas no cartão no Orçamento (06/12, pedido do Romulo)

- Contexto: o seguro do carro e algumas assinaturas são despesas fixas, mas pagas no cartão;
  o Romulo queria vê-las no Orçamento junto das fixas da conta e somar tudo.
- Migration `V8__despesa_fixa_no_cartao.sql`: `fixa BOOLEAN NOT NULL DEFAULT FALSE` em
  `compras` e `recorrencias` (tudo o que existia ficou desmarcado). Campo `fixa` nos
  Request/Response de compra e recorrência; check "Despesa fixa (mostrar no Orçamento)" no
  form de compra (`CheckFixa` em `form-compra.tsx`) e no de recorrência; selo "Fixa" no card
  da recorrência. Compra gerada por recorrência não tem o check: vale o da recorrência
  (a consulta usa `recorrenciaId`, então marcar depois pega também o que já foi gerado).
- Orçamento (`OrcamentoService.fixasNoCartao`, `ParcelaRepository.fixasDaFatura`):
  `fixasCartao` (parcelas fixas da fatura do mês + cobranças PREVISTAS de recorrências fixas,
  `previsto: true`) e `fixasCartaoTotal`. Tela: seção "Fixas no cartão" (acima das faturas)
  e "Custo fixo do mês" = despesas mensais da conta (`recorrenteId != null`) + fixas no cartão.
- **Decidido (Romulo): só para ver.** Sem "Paguei" (sai da conta quando paga a fatura) e
  fora de "Despesas + faturas" e do saldo previsto - senão contaria o mesmo valor duas vezes.
- Verificado: `mvn test` OK; API na conta de teste (seguro 10x fixo em jan e fev, compra
  comum fora, streaming previsto em fev, fatura sem mudança, desmarcar some, recorrência
  marcada depois puxa a compra já gerada); navegador desktop e celular (sem estouro).
- Local: V8 aplicada; backup antes em `cartoes-gestao-backups\cartoes_gestao-antes-V8-*.sql`.
  Produção: V8 só acrescenta colunas; backup do banco da VPS antes do deploy por precaução.

## v22 - consultas mais leves (07/12, revisão pedida pelo Romulo)

- **Painel**: os cards "Despesas mensais" e "Já devo em" usavam dois `GET /api/orcamento`
  inteiros (~34 SQL). Agora `GET /api/orcamento/painel` (`OrcamentoService.painel`): um
  `doPeriodo` dos dois meses + faturas do mês seguinte, 6 SQL. Mesmos números (conferido
  contra o Orçamento de dez/jan nas duas contas de teste). Front: `orcamentoDoPainel`,
  tipo `ProximoMesPainel` no `CardProximoMes`.
- **Orçamento**: 17 → 11 SQL. Uma busca de faturas (mês da tela ∪ início do controle..mês
  seguinte, filtrada em memória), uma de pendentes (até max(hoje+7, fim do mês)), e início do
  controle / conta padrão tirados da lista de contas já carregada. Resposta idêntica byte a
  byte à da versão anterior (9 meses x 2 contas comparados).
- Migration `V9__indices_consultas.sql`: só índices - transferências por (origem, data) e
  (destino, data) (saldo de cada conta e extrato), parcelas (compra_id, competencia),
  pagamentos_fatura (usuario_id, competencia).
- Local: V9 aplicada; backup antes em `cartoes-gestao-backups\cartoes_gestao-antes-V9-*.sql`.
  Produção: só índices (tabelas pequenas, cria na hora); backup da VPS antes por precaução.
- Ficou para depois (item 4 da revisão): dashboard com intervalo aberto até 2200 e saldos
  calculados duas vezes.

## v23 - gráfico de próximas faturas no card do cartão (07/12, pedido do Romulo)

- Tela Cartões: cada card ganhou "Próximas faturas" - barras na cor do cartão a partir da
  primeira fatura não vencida DAQUELE cartão (`RegraFatura.primeiraNaoVencida`, mesma regra do
  limite comprometido), até 12 meses, cortado no último mês com valor. Recorrentes ainda não
  lançados listrados por cima (fora do total). Embaixo: "Já comprometido: R$ X em N faturas"
  (+ "% do limite" se tiver limite); mouse/toque numa barra mostra o mês e o valor.
- Backend `GET /api/cartoes/proximas-faturas` (`ProximasFaturasService`, 3 SQL para todos os
  cartões). O comprometido conta TODAS as parcelas à frente (inclusive além dos 12 meses) e
  bate com o "em aberto" do dashboard. Front: `ProximasFaturasCartao` em `graficos.tsx`.
- O card é um botão (abre a edição): o clique no gráfico só escolhe a barra (stopPropagation).
  Bug achado no teste e corrigido: com mouse, hover selecionava e o clique desmarcava.
- Verificado: `mvn test`, tsc, lint; endpoint na conta de carga; navegador desktop e celular.

## v24 - fatura sem as despesas fixas (07/12, pedido do Romulo)

- Problema dele: o seguro do carro (compra parcelada marcada "Despesa fixa") deixa a fatura com
  cara de alta e esconde quanto ainda dá para gastar.
- **Faturas**: total decomposto em "Fixos X · variáveis Y"; botão **Ocultar fixos** tira da
  lista e dos totais as compras fixas e os previstos de recorrência fixa (gasto variável). A
  escolha fica no `localStorage` (`cartoes:faturas:semFixos`). Selo roxo "fixa" nos itens.
- **Cartões**: barras divididas - fixo embaixo em cor clara, variável em cima em cor cheia; no
  resumo "Fixos R$ X · fora deles R$ Y"; mês escolhido mostra fixos e variáveis.
- Regra de "fixa" igual à do Orçamento (v21): compra marcada OU gerada por recorrência fixa
  (`RecorrenciaRepository.idsFixas`, `ParcelaRepository.totaisFixosPorCartaoEMes`). Backend:
  `fixa` em `ItemFaturaResponse`/`ItemPrevistoResponse`, `totalFixo` em `FaturaResponse` e
  `FaturasDoMesResponse`, `fixo`/`comprometidoFixo` em `ProximasFaturas` (4 SQL). Sem migration.
- Verificado: `mvn test`, tsc, lint; API na conta de carga (somas por cartão e mês batem);
  navegador desktop e celular (dez/26 4.785,65 - 623,32 = 4.162,33; jan/27 com previstos fixos
  fora; preferência mantida ao recarregar).
- Deploy: backend primeiro (o front lê os campos novos).

## v25 - Contas fixas mostra as fixas do cartão (07/12, pedido do Romulo)

- Problema dele: o link "Contas fixas" do Orçamento abria só o cadastro de contas fixas; as
  recorrências e compras de cartão marcadas "Despesa fixa" não apareciam.
- Tela **Contas fixas**: nova seção "Fixas no cartão" embaixo de Receitas/Despesas, com as
  recorrências fixas ativas e não encerradas (valor por mês = `valorMensal`) e as compras
  marcadas fixa com parcela a vencer (valor da parcela). Cada linha leva para Recorrentes ou
  Lançamentos. Total "R$ X por mês" próprio, **fora** dos totais de contas fixas (já está na
  fatura; mesma decisão da v21).
- Backend: `GET /api/compras?fixas=true` (`CompraSpecs.fixasAvulsas`: `fixa` e sem
  `recorrenciaId`; as geradas por recorrência entram pela recorrência). Sem migration.
- Verificado: `mvn test`, tsc, lint; API numa conta de teste (só a compra fixa volta, sem a
  comum e sem as geradas por recorrência); navegador desktop e celular (sem estouro).
- Deploy: backend primeiro (sem o parâmetro novo o filtro é ignorado e viriam todas as compras).
  Depois o front passou a filtrar também (`fixa` e sem recorrência), então a ordem não importa.

## v26 - totais em destaque em Contas fixas (07/12, pedido do Romulo)

- Cards no topo (padrão do Orçamento): Receitas por mês, Despesas por mês, Fixas no cartão e
  **Total das fixas** = despesas + fixas no cartão (mesma conta do "Custo fixo do mês" do
  Orçamento), com "sobra R$ X das receitas" (vermelho se negativo). Total também no cabeçalho
  de cada lista. Só frontend.
- Verificado: tsc, lint; navegador desktop (4 cards) e celular (empilhados, sem estouro).

## v27 - limite de categorias por usuário (09/12, pedido do Romulo)

- Motivo dele: evitar que o usuário fique granular demais e perca o interesse em classificar.
- **Revisto no mesmo dia (Romulo): limite POR TIPO** - 15 de despesa e 6 de receita (padrão + 5
  e padrão + 2; 21 no total). `CategoriaService.MAX_DESPESA` / `MAX_RECEITA`. Só barra a
  CRIAÇÃO (400 "Limite de 15 categorias de despesa. Exclua ou reaproveite alguma antes de criar
  outra."); quem já tinha mais fica com elas. Vale também para o "+ Nova categoria…" do lançamento (mostra o erro do backend).
- Tela Categorias: "N de 15" / "N de 6" no título de cada seção; no limite, aviso em âmbar e o
  "+ Nova" da seção some; o botão do topo abre como receita se despesa estiver cheia e só
  desabilita com as duas cheias.
- Verificado: `mvn test`; API na conta de carga (despesa: a 6ª nova → 400; receita: a 3ª nova →
  400; 21 no total; apagadas depois); tsc e lint. Tela NÃO vista no navegador: havia outro `next dev` (não meu)
  na 3002 nesta pasta e o Next não sobe um segundo.

## v28 - 1 link compartilhado, 10 contas, 10 cartões (09/12, pedido do Romulo)

- **Link compartilhado: 1 por usuário** (era 20). Decisão dele: o mesmo link vai para quantas
  pessoas ele quiser; se alguém divulgar sem autorização, revoga (todos perdem o acesso) e
  cria outro. `CompartilhamentoService.MAX_POR_USUARIO = 1`, 400 "Você já tem um link. Revogue
  o atual antes de criar outro." Minha conta: o campo "Criar link" só aparece sem link
  ativo; texto explica o fluxo; placeholder "Nome do link. Ex.: Família".
- **Contas: até 10; cartões: até 10** por usuário, contando inativos (guardam o histórico).
  `ContaService.MAX_POR_USUARIO`, `CartaoService.MAX_POR_USUARIO` (+ `CartaoRepository.countByUsuarioId`).
  Telas Contas/Cartões: botão de criar desabilitado no limite, com aviso em âmbar.
- Todos os limites só barram CRIAR: quem já tinha mais fica com eles.
- Verificado: `mvn test`; API na conta de carga (4 contas + 6 → a 7ª nova 400; idem cartões;
  2º link 400; tudo apagado depois); tsc e lint. Telas não vistas no navegador (o `next dev`
  alheio na 3002 continuava no ar).

## v29 - filtro de datas em Lançamentos (09/12, pedido do Romulo)

- Lançamentos: campos **De / até** pela DATA DA COMPRA (um lado só também vale) + atalhos "Este
  mês", "Mês passado", "Últimos 30 dias" e "Limpar datas". Combina com busca, cartão, categoria
  e "só com parcelas a vencer". A fatura de cada compra continua na linha (compra de 28/11
  depois do fechamento aparece em novembro, com "fatura dez/26"); para ver por fatura, tela Faturas.
- Backend: `GET /api/compras?de=&ate=` (`CompraSpecs.compradaDesde/compradaAte`); `ate` antes de
  `de` → 400 "A data final é anterior à inicial". Sem migration.
- Contas/Cartões: contador "N de 10" sempre visível (Cartões alinhado à direita, como Contas).
  Painel: "Já comprometido a partir de <mês seguinte>" (era "depois deste mês").
- Verificado: `mvn test`, tsc, lint; API na conta de carga (nov/26 = 38; de 01/12 = 12 + até
  30/11 = 132 = 144 sem filtro; invertido 400); navegador desktop e celular ("Mês passado" →
  01/11 a 30/11, 38 compras; sem estouro). Para ver a tela com o `next dev` alheio na 3002,
  rodei uma cópia da pasta no scratchpad com `--webpack` (o Turbopack recusa node_modules por junction).

## v30 - Lançamentos com débito/Pix e transferências; Orçamento só com fixas (09/12, pedido do Romulo)

- Pedido dele: o Orçamento é para ver os FIXOS e o que entra; o gasto variável (débito/Pix)
  fica em Lançamentos.
- **Lançamentos** junta, por data: compras no cartão (**bolinha** na cor do cartão), despesas
  avulsas no débito/Pix (**quadradinho vermelho**, "Débito/Pix · conta", "◷ agendado" se
  futura) e transferências (**quadradinho verde**, "Itaú → CDB"). Legenda acima da lista.
  Select "Tudo / Todos os cartões / cada cartão / Débito/Pix / Transferências"; categoria tira
  as transferências; "só com parcelas a vencer" e escolher um cartão deixam só compras. Clicar
  num débito abre o form de despesa (editar/excluir); numa transferência, pergunta se exclui.
  Aceita `?tipo=debito&de=&ate=` na URL.
- Backend `GET /api/lancamentos` (`lancamento/LancamentoService`): três consultas filtradas no
  banco (`CompraService.especificacao` extraído de `listar`, `MovimentoRepository.despesasAvulsas`,
  `TransferenciaRepository.paraLista`; sem filtro = datas 1900..9999 e busca "%", para não mandar
  parâmetro nulo ao Postgres), junção/ordem/página em memória, resposta montada só para a página.
  Débito/Pix = movimento DESPESA sem `recorrenteId` (receitas avulsas continuam no Orçamento).
- **Orçamento**: a lista de Despesas mostra só as fixas (↻) + uma linha "Débito/Pix do mês (N) ·
  ver em Lançamentos → R$ X" (link com o mês). Totais, "Despesas + faturas" e saldo previsto NÃO
  mudaram (o débito saiu da conta). Receitas (inclusive extras) e faturas com "Pagar" ficam.
- Contexto (Romulo, 09/12): as despesas "Cartão X - Fatura 12/26" de dezembro foram o acerto do
  saldo inicial (faturas fechadas antes de ele começar a lançar; o sistema não tem fatura de
  dez/26), estão certas. De janeiro em diante as faturas são pagas pelo "Pagar".
- Verificado: `mvn test`, tsc, lint; API na conta de carga (144 compras + 2 débitos + 31
  transferências = 177; tipo, categoria com débito, busca em nome de conta, dez/26, emAberto =
  112 igual a `/api/compras`, invertido 400, sem token 401; dados de teste apagados); navegador
  desktop e celular (lista misturada, form do débito, linha de resumo no Orçamento levando a
  Lançamentos já filtrado).
- **Ajuste (Romulo, mesmo dia):** saiu a linha "Débito/Pix do mês" do Orçamento. A seção Despesas
  lista e soma só as fixas (↻); o débito/Pix segue só em Lançamentos, mas continua dentro de
  "Despesas + faturas" e do saldo previsto (é dinheiro que saiu da conta).
- **Ajuste 2 (Romulo, mesmo dia):** o card **"Despesas + faturas"** do Orçamento (e o "pago")
  passou a somar só as despesas FIXAS + as faturas (`OrcamentoService`, `despesasFixas`).
  Débito/Pix/transferência = dia a dia, aparece no saldo das contas e em Lançamentos. O **saldo
  previsto não mudou**: ele parte do saldo das contas no fim do mês (que já desconta o
  avulso, inclusive o agendado) + pendentes + faturas sem pagamento. Conferido na API: Pix de
  50 hoje e agendado de 30 → saldo hoje -50, previsto -80, "Despesas + faturas" igual.
  (Eu tinha dito ao Romulo que tirar o avulso estragaria o previsto - estava errado.)
- **Compra fixa só parcelada (Romulo, 09/12):** o check "Despesa fixa" do form de compra só
  aparece a partir de **2 parcelas** (à vista não se repete; assinatura/anuidade é Recorrente,
  que tem o check próprio). Trocar para 1x desmarca ao salvar. Backend aplica a mesma regra
  (`CompraService`: `fixa && qtdParcelas >= 2`). Compras 1x já marcadas antes perdem a marca
  na próxima edição (sem migration). Conferido na API: 1x+fixa → false; 2x → true; 2x
  editada para 1x → false.
- **Cartões: "Ainda devo nos cartões: R$ X" (Romulo, 09/12):** linha discreta à esquerda do
  contador "N de 10", soma do `comprometido` de `/api/cartoes/proximas-faturas` (todas as
  parcelas a partir da primeira fatura não vencida de cada cartão). Só frontend. Fatura paga
  ANTES de vencer continua somando até a data de vencimento (a regra é de calendário).
  Conferido com tsc/lint; tela não vista no navegador.

## v31 - gráfico "Receitas x Despesas" no painel (09/12, pedido do Romulo)

- Card novo no painel, abaixo de "Faturas mês a mês" (fora do link compartilhado). Por mês:
  barra verde de **receitas**; barra empilhada de **despesas** = fixas (cinza) + faturas
  (âmbar) + débito/Pix (vermelho); barra azul de **guardado** (só aparece se houver). Liso =
  já aconteceu; listrado = previsto. Embaixo de cada mês: **sobra** (receitas - despesas) e,
  na 2ª linha, **depois de guardar** (sobra - guardado). Hover/toque mostra o detalhe.
- Decisões do Romulo: débito/Pix ENTRA nas despesas (cor própria) - aqui é "para onde o
  dinheiro foi", diferente do Orçamento (compromissos); transferência entre correntes não
  entra; corrente → poupança/investimento = **guardado** (não é gasto), resgate desconta.
- Backend `GET /api/dashboard/receitas-despesas` (`dashboard/ReceitasDespesasService`): meses
  de max(hoje-5, início do controle) a hoje+3; só contas do dia a dia (sem conta = dia a dia),
  igual ao saldo do Orçamento. Realizado pela data do pagamento (≤ hoje); previsto = agendados,
  pendentes (do mês atual em diante, pelo vencimento), contas fixas dos meses ainda não gerados
  (`RegraOrcamento.mesesAGerar`), faturas sem pagamento no mês do vencimento (as vencidas antes
  do início do controle ficam fora). Faturas pagas entram pela data do pagamento. Recorrentes
  de CARTÃO ainda não lançados não entram nas faturas previstas (só parcelas já lançadas).
- Verificado: `mvn test`, tsc, lint; API na conta de carga (dez = 5.500 fixas + 4.855,65
  faturas = "Despesas + faturas" do Orçamento; freela, salário fixo projetado em jan, Pix +
  agendado, aporte e resgate nos meses certos; dados de teste apagados); navegador desktop e
  celular (hover, sem estouro).

## v32 - "Esqueci minha senha" (09/12, pedido do Romulo)

- Login ganhou o link **Esqueci minha senha** → `/esqueci-senha` (informa o e-mail) → e-mail com
  botão "Criar senha nova" → `/redefinir-senha#<token>` (senha nova + confirmação).
- Envio pelo **SMTP do Commander** (escolha do Romulo, em vez do Resend): `notificacao/EmailService`
  (cópia enxuta do Commander, assíncrono no pool `emailExecutor`, best-effort - sem `MAIL_HOST`
  só avisa no log, nunca com o link). `spring-boot-starter-mail`; config `spring.mail.*`,
  `notificacao.email-remetente` (`MAIL_FROM`) e `app.url-publica` (`APP_URL_PUBLICA`, default
  produção). Em produção os `MAIL_*` vão no `/opt/cartoes/.env` (ver DEPLOY.md, "E-mail").
- Regras (`auth/RedefinicaoSenhaService`, migration `V10__redefinicoes_senha.sql`): token de
  256 bits (mesmo gerador dos links compartilhados), banco guarda só o SHA-256; vale **30 min**
  e **uma vez**; o pedido responde sempre 204 (não revela quem tem conta); **máx. 3 links por
  conta por hora** (os demais são ignorados em silêncio); redefinir **desconecta todos os
  aparelhos** e invalida os outros links pendentes; faxina diária 03:40 dos pedidos com +1 dia.
  Token depois do `#` (fora de logs/Referer) e a tela o tira da barra de endereço ao ler.
- Bug achado no teste e corrigido: no dev (StrictMode) o efeito roda 2x - a 2ª leitura achava o
  hash já limpo e mostrava "Link incompleto". Agora a leitura vazia não apaga o token lido.
- Verificado: `mvn test`, tsc, lint; API numa conta de teste (cadastro → 3 pedidos geram 3
  links de 30 min e o 4º é ignorado; e-mail inexistente 204 sem envio; e-mail inválido 400;
  link vencido/usado/lixo 400; senha curta 400; senha nova entra; aparelhos e links pendentes
  apagados); navegador desktop e celular (link no login, tela de pedido, redefinir com token,
  senhas diferentes, link já usado). Conta de teste apagada.
- **Produção (09/12): funcionando.** `MAIL_*` copiados do `/opt/condominio/.env` para o
  `/opt/cartoes/.env` e acrescentados no `cartoes-backend` do `/opt/cartoes/docker-compose.yml`
  (backup `docker-compose.yml.bak`); SMTP Hostinger, remetente `nao-responda@`, login `commander@`.
  E-mail chegou na caixa de entrada (não no spam) e o Romulo redefiniu a senha pelo link.
- Local: V10 aplicada; backup antes em `cartoes-gestao-backups\cartoes_gestao-antes-V10-*.sql`.

## v33 - Administração de usuários e plano anual por Pix (09/12, pedido do Romulo)

- Objetivo dele: menu de admin para ver/gerir contas e, em breve, cobrar **R$ 39,90 por 1 ano**
  via Pix. Escolheu a liberação **manual** (sem intermediário): a pessoa paga, manda o comprovante
  no WhatsApp da Romtech e ele clica "+1 ano". Automático (Mercado Pago/Asaas/Efí com webhook)
  fica para quando tiver mais clientes - só preencheria a mesma data.
- Migration `V11__administracao_e_acesso.sql`: `usuarios.admin`, `bloqueado_em`, `acesso_ate`
  (último dia com acesso, inclusive; NULL = sem prazo - todas as contas antigas). Conta nova:
  **15 dias grátis contando o dia** (`RegraAcesso.fimDoTeste`). Admin ligado à mão no banco
  (DEPLOY.md, "Administração e plano anual").
- **Bloqueio e prazo valem na hora**: o `JwtAuthenticationFilter` consulta a conta a cada
  requisição (`UsuarioRepository.situacao`). Bloqueada/apagada → 401; login bloqueado → 403
  "Sua conta está bloqueada" (só depois da senha certa). Vencida → login entra
  (`acessoVencido` na sessão) e a API responde **402** em tudo, menos `/api/auth/**` e
  `/api/assinatura`; o front (`chamar` em `api.ts`) vai para `/renovar`. Link compartilhado
  (`/ver`) de conta vencida/bloqueada também para (404) e volta ao liberar.
- **Tela /renovar** (`AssinaturaController`): Pix **estático** gerado pelo próprio sistema
  (`BrCodePix`, BR Code com valor e **txid = código da conta MF00012**, CRC16 conferido contra o
  exemplo do manual do BC em `BrCodePixTest`) + QR em SVG (zxing, `QrCodeSvg`), copiar código,
  botão do WhatsApp com mensagem pronta (e-mail + código) e "Já paguei, verificar liberação".
  Preço/chave/nome/cidade/WhatsApp no `application.yml` (`app.plano`, `app.pix`, `app.whatsapp`),
  com variável de ambiente para trocar. Minha conta mostra "Plano: acesso até X · Renovar".
- **Tela /admin** (menu só com `sessao.admin`; a API confere no banco - 403): cards (contas,
  ativas, vencem em 7 dias, vencidas · bloqueadas, clicáveis como filtro), busca por
  nome/e-mail/código, filtro de situação; por conta: cadastro, último acesso, nº de cartões,
  lançamentos e aparelhos (**nada financeiro** - decisão do Romulo), "+1 ano" (soma do fim atual
  se ainda vale, senão de hoje), "Alterar data"/"Sem prazo", Bloquear (derruba os aparelhos)/
  Desbloquear, Excluir (digitar o e-mail da conta; apaga tudo em cascata). Não age na própria
  conta nem em outro admin.
- Bug achado no teste e corrigido: o redirecionamento do 402 estava no AppShell, mas o painel só
  monta o AppShell depois de carregar os dados (as chamadas que dão 402) → tela branca. Agora
  `chamar` navega direto. Também: `select new` do Hibernate não acha record aninhado
  (`SituacaoAcesso` foi para arquivo próprio) - o `mvn test` não pegou (não sobe o contexto).
- Verificado: `mvn test` (+ `BrCodePixTest`, `RegraAcessoTest`), tsc, lint; API ponta a ponta em
  contas de teste (40 verificações: 15 dias, 403/401, lista com contagens, Pix/QR/WhatsApp,
  402 + liberado na hora com o mesmo token, +1 ano duas vezes, bloquear/login 403/senha errada
  401, link compartilhado, excluir com dados em cascata); navegador desktop e celular (login
  vencido → /renovar, painel → /renovar, "Já paguei" sem liberação, admin +1 ano, modal de
  excluir, sem estouro de largura). Contas de teste apagadas.
- Local: V11 aplicada; backup antes em `cartoes-gestao-backups\cartoes_gestao-antes-V11-*.sql`.
- Sessões antigas não têm `admin`: o Romulo precisa sair e entrar para ver o menu.
- **Validade sempre à vista (Romulo, mesmo dia):** pílula "Acesso até dd/mm/aaaa" no topo (ao lado
  do nome no desktop; linha embaixo do menu no celular), leva a `/renovar`. Faltando 7 dias ou
  menos fica âmbar com "faltam N dias · Renovar". Sem prazo (conta do Romulo e antigas) não
  aparece. O prazo fica em `cartoes:acesso` (fora da `Sessao`, que é estável) e é regravado a
  cada resposta de sessão (login, cadastro, renovação do token, troca pelo aparelho, "Já
  paguei") - o "+1 ano" do admin aparece em até ~3 min de uso. Sessão de antes disso busca uma
  vez ao abrir. Só frontend. Verificado: tsc, lint; navegador desktop e celular (conta de teste
  com 3 dias, âmbar, sem estouro de largura); conta de teste apagada.

## v34 - confirmação de e-mail no cadastro (10/12, pedido do Romulo)

- Decisão dele: **só entra depois de confirmar** (opção recomendada; a outra era entrar com aviso).
- Migration `V12__confirmacao_email.sql`: `usuarios.email_confirmado_em` (todas as contas que já
  existiam ficaram confirmadas = `created_at`) e tabela `confirmacoes_email` (mesmo desenho do
  "Esqueci minha senha": só o SHA-256 do token; vale **24 h**, uma vez; máx. **3 e-mails por
  hora** por conta; faxina 03:45 dos links com +2 dias).
- **Cadastro não loga mais**: responde `{email}` e manda o link `/confirmar-email#<token>`. A tela
  mostra "Conta criada! Falta confirmar o e-mail" com **Reenviar o link**. Abrir o link confirma
  e já entra (vai para Cartões). Os **15 dias grátis contam da confirmação**.
- Login com e-mail não confirmado (senha certa): 403 com `error = "Email Not Confirmed"`
  (`EmailNaoConfirmadoException`); o login mostra o mesmo aviso com "Reenviar". Senha errada
  continua 401 (não revela a conta).
- E-mail já cadastrado mas **nunca confirmado** pode ser cadastrado de novo (nome e senha novos,
  link novo): senão quem digitasse o e-mail de outra pessoa travaria aquele e-mail. Confirmado
  → 409 como antes. Redefinir a senha pelo e-mail também confirma (provou ser dono do e-mail).
- Administração: situação **"E-mail não confirmado"** (chip e filtro) com **Reenviar link** e
  **Confirmar e-mail** (à mão, com confirmação - para quem não recebeu o e-mail).
- Verificado: `mvn test`, tsc, lint; API (31 verificações: cadastro sem token, login 403 com
  código, senha errada 401, recadastro sem duplicar categorias, reenvio 204/limite/inválido 400,
  link lixo/vencido/usado 400, confirmar entra com 15 dias, 409 depois de confirmado, admin
  reenviar/confirmar e 403 para não admin, redefinir senha confirma, nenhuma conta antiga sem
  confirmação); navegador desktop e celular (cadastro → aviso, login → aviso + "Enviado",
  link → Cartões com "Acesso até", admin com o chip). Contas de teste apagadas.
- Bug achado no teste e corrigido: a checagem tinha caído no método de confirmar, não no login.
- Local: V12 aplicada; backup antes em `cartoes-gestao-backups\cartoes_gestao-antes-V12-*.sql`.
- **Depende do SMTP**: sem e-mail funcionando ninguém novo entra (produção já tem, v32). Se um
  cliente não receber, o admin confirma à mão.

## v35 - painel só com lançamentos do dia a dia (11/12, pedido do Romulo)

- Saiu o botão **+ Despesa mensal** do painel. Ficam **+ Cartão**, **+ Débito/Pix**, **+ Receita**
  (mantida por facilitar) e **⇄ Transferir** - 2x2 no celular, em linha no desktop. Despesa mensal
  (conta fixa: água, luz, aluguel) se cadastra no Orçamento ("+ Despesa" com "Repetir todo mês")
  ou em Contas fixas ("+ Nova conta fixa"). O `modo="mensal"` do `FormMovimento` continua no
  componente, sem uso. Só frontend; tsc e lint OK; tela não vista no navegador.
- **Faturas abrem fechadas (mesmo dia):** todos os cartões começam recolhidos (só o cabeçalho:
  situação, fechamento/vencimento, total, previsto e fixos), para ver todas as faturas sem rolar;
  clicar abre os lançamentos. Trocar de mês fecha de novo. Não muda a performance (a tela já
  busca tudo numa consulta só) - é organização. Só frontend; tsc e lint OK.

## v36 - cards do painel com cara de cartão de crédito (11/12, pedido do Romulo)

- `components/cartao-credito.tsx` (`CartaoCredito`): degradê na cor do cartão (até 62% mais
  escuro), chip dourado, símbolo de aproximação, "Fatura <mês>" + valor em destaque, barra do
  limite (branca; âmbar a partir de 70%, vermelha a partir de 90%) ou "a vencer · sem limite",
  e "Fecha dd/mm · Vence dd/mm" embaixo. Cor clara (luminância > 0,55, ex.: amarelo) troca o texto
  para escuro. Levanta de leve no hover quando é link; o link compartilhado (`/ver`) usa o mesmo
  card, sem hover. Mesmos dados de antes (só frontend).
- Também: o card "Despesas mensais" vazio mandava usar "+ Despesa mensal" (botão que saiu na
  v35); agora diz "Cadastre em Contas fixas".
- Verificado: tsc, lint; navegador desktop (3 colunas) e celular (empilhados, sem estouro) com 4
  cartões de teste (roxo, laranja sem limite, amarelo, quase preto). A API de teste não sobe pela
  sandbox (loopback, ver v4): usei a API local do Romulo na 8081 com uma conta de teste, já apagada.

## v37 - formulários e modais no celular (13/12, achado do Romulo no iPhone)

- Problema: tocar num campo do modal (ex.: Débito/Pix) dava zoom na página e o "Salvar" ficava
  cortado à direita; ele tinha que tirar o zoom com os dedos.
- Causas e correções (valem para todos os formulários e modais):
  - **Fonte dos campos < 16px** → o Safari do iPhone dá zoom ao focar. `globals.css`: no celular
    (< 640px) input/select/textarea com 16px; desktop segue `text-sm`. Os dois campos com
    `!text-xs` (fatura da compra em `form-compra.tsx`, link compartilhado em Minha conta) viraram
    `!text-base sm:!text-xs`.
  - **Campo de data do iOS** tem largura mínima própria e estourava a coluna: sem aparência
    nativa no celular (`appearance: none`, `min-width: 0`). `Campo` ganhou `min-w-0`.
  - **Formulários em 2 colunas** (`grid grid-cols-2`) agora empilham no celular
    (`grid gap-3 sm:grid-cols-2`): cartões, contas, contas fixas, extrato, recorrentes, compra,
    orçamento.
  - **Modal**: altura `92dvh` (acompanha a barra do navegador/teclado), `overscroll-contain` e
    folga da área segura embaixo. Viewport com `interactive-widget=resizes-content` (Android: o
    teclado encolhe a página e o modal fica acima dele).
- Verificado: tsc, lint; navegador em 375 px - Débito/Pix, Receita, Compra, Nova/Editar conta,
  Novo cartão, Nova conta fixa, Nova recorrência, Nova despesa/receita do Orçamento: todos os campos
  16px e nada passa da largura; desktop 1280 continua 14px e em 2 colunas. NÃO testado num iPhone
  de verdade (o zoom do Safari não se reproduz no navegador de teste) - conferir em produção.

## v38 - nomes e ordem do menu (13/12, sugestão minha aprovada pelo Romulo)

- Menu: **Painel · Gastos · Faturas · Meu mês · Cartões · Bancos · Assinaturas · Categorias**
  (era Painel, Orçamento, Contas, Cartões, Lançamentos, Recorrentes, Faturas, Categorias).
  Gastos = `/lancamentos`, Meu mês = `/orcamento`, Bancos = `/contas`, Assinaturas = `/recorrentes`.
- Só o texto mudou: **rotas, código, API e banco continuam com os nomes antigos** (favoritos e
  links seguem valendo). Títulos das telas e os textos que citavam os nomes antigos foram
  trocados junto ("Nova assinatura", "na tela Bancos", "Despesa fixa (mostrar em Meu mês)",
  "assinaturas previstas" nos gráficos...). Nas conversas, "Orçamento" = tela Meu mês.
- Ficou de propósito: "+ Nova conta" dentro de Bancos e o destaque "Orçamento do mês" do login.
- Verificado: tsc, lint. Tela não vista no navegador (só troca de texto).

## v39 - importar a fatura passada em PDF (13/12, pedido do Romulo)

- Objetivo dele: no cadastro inicial, subir a última fatura fechada e o sistema cadastrar as
  compras parceladas; depois só falta lançar as compras da fatura aberta.
- Decisões dele: leitura **com IA (Claude)** em vez de um leitor por banco; por padrão entram
  **só as parceladas a vencer** (à vista e últimas parcelas aparecem desmarcadas, escondidas atrás
  de "Mostrar também...").
- Tela **Cartões → Importar fatura** (`components/importar-fatura.tsx`, só aparece se o servidor
  tiver a chave e houver cartão ativo): escolhe cartão + PDF → `POST /api/cartoes/{id}/importar-fatura`
  (multipart, até 8MB, confere o "%PDF") devolve a **prévia, sem gravar**. Cada linha "03/10 de R$
  100" vira a compra inteira: 10x, total R$ 1.000, 1ª fatura = fatura lida - 2 meses
  (`RegraImportacao`, com testes). A fatura lida sai do **vencimento** que a IA achou no PDF (sem
  ele: última fatura fechada do cartão, com aviso); dá para trocar o mês na prévia e a 1ª fatura é
  recalculada na tela. Categoria = mesma sugestão do lançamento manual (trocável por linha).
  "Parece já cadastrada" (mesmas parcelas, total ±1 centavo por parcela, data ±5 dias) vem
  desmarcada. Pagamentos/estornos são ignorados (contados).
- Gravar: `POST /api/compras/lote` (`CompraService.criarVarias`, até 300, **tudo ou nada**), com
  observação "Importada da fatura <mês>".
- IA (`importacao/LeitorFaturaIa`): SDK `anthropic-java` 3.16.0, endpoint beta com structured
  output (`FaturaLida`/`LinhaLida`), modelo `claude-opus-5-5` (effort medium), **fallback
  automático da API** se o modelo recusar (`fallbacksDefault`). Chave em `ANTHROPIC_API_KEY`
  (DEPLOY.md, "Importar fatura"); `IA_MODELO` troca o modelo. Limite de **10 leituras por usuário
  em 24 h** (em memória - reiniciar zera). Log só com tamanho/linhas/tokens. Erros: sem chave 503
  "não está configurada"; API fora/chave errada 503 "Tente de novo"; recusa ou fatura grande
  demais 400. Proxy do Next com `experimental.proxyTimeout` 180 s (padrão 30 s).
- Custo estimado com Opus 5.5 ($4/$20 por milhão de tokens): uns US$ 0,10-0,20 por fatura de
  poucas páginas. Não medido com fatura real.
- Verificado: `mvn test` (+ `RegraImportacaoTest`), tsc, lint; API local (backend na 8082 com chave
  falsa): não-PDF 400, >8MB 400, cartão de outro 404, sem token 401, chave inválida 503 com
  mensagem, lote 201 e lote com um item ruim 404 **sem gravar nenhum**; navegador com a resposta da
  IA simulada: prévia (duplicada desmarcada, à vista escondida), celular sem estouro e campos 16px,
  trocar mês nov/26 → "2/12" gravou com 1ª fatura out/26, categoria e observação salvas.
- **NÃO testado com uma fatura real** (sem chave da API aqui). Primeiro teste de verdade: na VPS,
  com a chave, subir uma fatura do Romulo e conferir a prévia antes de cadastrar.

## v40 - importar fatura com PDF protegido por senha (14/12, pedido do Romulo)

- Muitos bancos protegem a fatura com senha (parte do CPF). Antes dava "Tente de novo em alguns
  minutos" (enganoso). Agora: o backend abre o PDF com a **PDFBox 3.0.5** (`AberturaPdf`) antes de
  mandar à IA. Sem senha → 400 com `error = "PDF Password"` ("Esse PDF tem senha..."); a tela
  mostra o campo **Senha do PDF** e reenvia (`senha` opcional no multipart). Senha errada → mesmo
  código, "Senha do PDF incorreta". Senha certa (ou PDF só com restrição de cópia/impressão) →
  cópia **sem proteção, só em memória**, vai para a IA. A senha não é guardada nem logada.
- Abrir o PDF vem **antes** de contar o uso do dia: tentativa sem senha/senha errada não gasta
  leitura da IA. Arquivo quebrado → 400 "Não deu para abrir o PDF".
- `commons-logging` excluído da PDFBox (o Spring já traz o `spring-jcl`; o jar duplicado dava aviso).
- Verificado: `mvn test` (+ `AberturaPdfTest`: sem proteção volta igual, sem senha/errada/certa,
  só restrição de cópia, arquivo quebrado); API local na 8082 com PDF AES-256 de teste (400 / 400 /
  certa passa e chega na IA - 503 pela chave falsa); log sem a senha; navegador (campo aparece,
  "incorreta", certa segue); tsc e lint (tsc numa cópia: o `next dev` do Romulo na 3002 estava
  reescrevendo `.next/dev/types`). Conta de teste apagada.
- Deploy: backend primeiro (o front manda `senha`; o backend antigo ignoraria e daria 503).
- A pedido do Romulo, a tela não cita mais o Claude/Anthropic: fica só "O PDF é usado só para ler os
  lançamentos e não fica guardado no sistema." (a política de privacidade ainda precisa citar o
  envio a um serviço de IA externo).

## v41 - política de privacidade (14/12, pedido do Romulo)

- Não existia. Página pública **/privacidade** (`app/privacidade/page.tsx`, sem login): controladora
  Romtech Soluções (CNPJ da chave Pix), dados guardados, **Importar fatura** (PDF enviado à
  Anthropic, nos EUA, só para a leitura; não guardado; senha não guardada; sem treino; transferência
  internacional art. 33 LGPD; opção de cadastrar à mão), finalidades, fornecedores (hospedagem,
  e-mail, IA), segurança/retenção, direitos do titular (pedido pelo WhatsApp da Romtech com o e-mail
  da conta; ANPD). Aqui o fornecedor de IA é nomeado de propósito (transparência da LGPD); na tela
  de importação, não.
- Links: rodapé do login, "Ao criar a conta, você concorda com a Política de privacidade" no
  cadastro, "Saiba mais" na nota da importação. Data da versão em `ATUALIZADA_EM` - trocar quando o
  texto mudar. Não há exclusão de conta pelo próprio usuário: é pedida e feita pelo admin.
- Texto escrito por mim, não revisado por advogado. Verificado: lint; página no `next dev` do Romulo
  (3002), desktop e celular sem estouro; link no login.
- Importar fatura ganhou um selo amarelo ao lado do título: "⚠ A fatura será descartada após a
  importação das compras" (`Modal` aceita `aoLadoDoTitulo`).
- Ajuste (v42): a política cita os 4 últimos dígitos do cartão (`cartoes.final_cartao`), que o
  sistema guarda se a pessoa informar.

## v42 - revisão de consultas e gargalos (14/12, pedido do Romulo)

- Medido numa base de carga descartável (3 mil usuários, 900 mil compras, 5 milhões de parcelas,
  600 mil movimentos, no mesmo Postgres, banco `cartoes_carga`, apagado depois): todas as consultas
  principais (fatura, somas por cartão/mês, saldos, extrato, lançamentos, pagos do período) usam
  índice e rodam em 1-12 ms. O custo cresce com o histórico de CADA usuário, não com o total.
- Corrigido:
  - **V13** (`V13__indices_categoria.sql`): índices parciais em `compras(categoria_id)` e
    `movimentos(categoria_id)`. Apagar uma categoria (ou uma conta, que apaga as categorias em
    cascata) fazia o `ON DELETE SET NULL` varrer as tabelas inteiras de todos os usuários: 120 ms
    → 9 ms por categoria na base de carga (uma conta com 21 categorias levava ~2,5 s).
  - `ParcelaRepository.fixasDaFatura` / `totaisFixosPorCartaoEMes`: a subconsulta das assinaturas
    fixas olhava as de TODOS os usuários; agora filtra por `usuarioId`.
  - Painel (`DashboardService`): 3 somas de parcelas sobre faixas sobrepostas → 1 (série,
    comprometido futuro e limite em aberto saem da mesma lista). Saiu `emAbertoPorCartao`.
    Era o item pendente da v22.
  - Painel (front): trocar o mês recarregava 6 endpoints; agora só `dashboard` e `faturas` do mês.
    Contas, últimos 7 dias, receitas x despesas e o card do próximo mês carregam ao abrir e depois
    de lançar algo.
- Verificado: `mvn test`; backend novo (8082) x o do Romulo (8081, código antigo) na conta de carga:
  11 respostas idênticas byte a byte (painel em 4 meses, faturas, Meu mês em 3 meses, próximas
  faturas, card do painel, receitas x despesas); navegador: troca de mês = 2 chamadas; lint.
- Visto e deixado como está: `criarVarias` (importação) faz 2 SELECTs por compra (cartão e
  categoria) - irrelevante para ~30 compras; `historicoDeCategorias` lê até 1.000 linhas por
  sugestão (com índice, ~1 ms); Administração conta compras/movimentos de todos com GROUP BY
  (~125 ms com 3 mil usuários - só o admin abre).
- Observação: apagar um usuário depende da ORDEM em que as FKs foram criadas (`compras.cartao_id`
  não tem cascata; funciona porque a cascata de `compras.usuario_id` roda junto). Num banco
  recriado por `pg_dump --schema-only` a exclusão falhou. Produção foi criada pelas migrations, OK.
- Local: V13 aplicada; backup antes em `cartoes-gestao-backups\cartoes_gestao-antes-V13-*.sql`.
  Produção: só índices (CREATE INDEX em tabelas pequenas, instantâneo).

## v43 - painel, Meu mês e categorias com design novo (14/12, protótipos aprovados pelo Romulo)

- Protótipos (página de design privada) aprovados: "As três". Feito:
  1. **Painel**: destaque escuro no topo "Como está <mês>" (sempre o mês de hoje): saldo das contas
     do dia a dia, ainda entra / ainda sai até o fim do mês (contas x faturas), pílulas das contas, e
     "Sobra prevista" ou "Falta para fechar o mês" (âmbar) com a barra de % das contas do mês pagas.
     Mesmo número do saldo previsto de Meu mês. Backend: `resumo` (`ResumoMesPainel`) no
     `GET /api/orcamento/painel` (`OrcamentoService.resumoDoMes`; nulo sem contas). Os 4 cards viraram
     compactos com ícone (fixas, já devo, faturas, comprometido). Categorias e Últimos 7 dias lado a
     lado. Gráficos (faturas mês a mês, receitas x despesas, rosca por cartão) foram para **Análises**,
     recolhida por padrão (escolha guardada em `localStorage` `painel.analises`). O link compartilhado
     (`/ver`) continua com os gráficos abertos e sem o destaque.
  2. **Meu mês**: card largo com o previsto em contexto ("você termina <mês> com R$ X" ou "faltam
     R$ X", âmbar, com a barra do pago); um aviso âmbar só para as contas vencidas sem "Paguei" (no
     lugar do chip vermelho); linhas com o selo "venceu" e botão âmbar. Vermelho de saldo negativo
     virou âmbar (painel também).
  3. **Por categoria**: barra na cor da categoria (vermelha só acima do limite) e selo "N% do limite"
     a partir de 80%.
- Não feito (itens 4 a 10 da revisão de design): menu inferior no celular, filtros de Gastos, Faturas
  vazia no desktop, fonte/cor da marca, estados vazios.
- Verificado: `mvn test`, tsc, lint; API na conta de carga (resumo do painel = saldo previsto e
  "Despesas + faturas" de Meu mês de dez/26); navegador 1280 e 375 (sem estouro), Análises abre e guarda.
- Pendente combinado: aviso por e-mail ao admin quando acabarem os créditos da IA (com mensagem clara
  na tela); exclusão de usuário sem depender da ordem das FKs (ver v42).

## v44 - barra de navegação embaixo no celular (14/12, item 4 da revisão de design)

- Celular (< 640px): o menu do topo (que cortava na lateral) some e entra uma barra fixa embaixo
  (`BarraCelular` em `components/app-shell.tsx`): **Painel · Gastos · Meu mês · Cartões · Mais**,
  com ícones. "Mais" abre uma folha com Faturas, Bancos, Assinaturas, Categorias (e Administração
  para admin), Minha conta e Sair; fecha ao trocar de tela ou tocando fora. "Mais" fica marcado
  quando a tela atual está dentro dele. `main` ganhou folga embaixo no celular; modais (z-50) ficam
  por cima da barra (z-40). Desktop sem mudança. Só frontend.
- Verificado: tsc, lint; navegador 375 (barra, folha, Faturas pelo Mais, sem estouro) e 1280 (menu
  do topo como antes, sem a barra). NÃO testado num iPhone de verdade (área segura do fundo).

## v45 - "Zerar dados" na Administração (23/12, pedido do Romulo)

- Substitui o script SQL que ele rodava na VPS: botão **Zerar dados** em cada conta, com o e-mail da
  conta digitado como confirmação (mesmo modal do Excluir, agora `ModalConfirmarEmail`). Não aparece
  na própria conta nem na de outro admin; a API recusa também (400), e quem não é admin recebe 403.
- `POST /api/admin/usuarios/{id}/zerar-dados` → `usuario/LimpezaDadosService.zerar` (uma transação,
  tudo ou nada): apaga pagamentos de fatura, transferências, ajustes, movimentos, contas fixas,
  compras (parcelas em cascata), assinaturas, cartões, contas, categorias e o link compartilhado, e
  recria as categorias padrão. **Ficam**: cadastro, senha, prazo de acesso e aparelhos conectados.
- ⚠️ Tabela nova com dados do usuário precisa entrar na lista `TABELAS` do serviço, na ordem das FKs.
- O serviço não depende de admin: "inicialmente" só o admin vê; dá para oferecer ao próprio usuário
  depois (Minha conta).
- Sem migration. Verificado: `mvn test`, tsc, lint; API numa CÓPIA do banco local (`cartoes_teste`,
  apagada): 403/401/400, as 11 tabelas zeradas (14 categorias padrão), dados dos outros usuários e
  cadastro/senha/prazo iguais, telas da conta zerada respondem 200, repetir não duplica categorias;
  navegador em 375 px pelo botão, sem estouro.
- Painel (24/12, pedido do Romulo): a linha "Fora da conta (poupança, investimento)" do destaque virou
  link para Bancos ("Ver em Bancos →"). Só frontend; tsc e lint; não vista no navegador.
- Painel (24/12): a seção recolhida "Análises" passou a se chamar **Gráficos** (só o texto; a chave `painel.analises` do navegador continua).
- Gastos (24/12, pedido do Romulo): dois botões no topo, **+ Cartão** (era "+ Nova compra") e
  **+ Débito/Pix** (mesmo formulário do painel, `modo="debito"`); ao salvar, a lista recarrega. Só
  frontend; tsc e lint; não vista no navegador.
- Painel (24/12): essa linha virou "Em investimentos e poupanças: R$ X", com o link para Bancos no próprio valor (sublinhado), sem o "Ver em Bancos →".
- Painel (27/12, pedido do Romulo): título "Por categoria" virou **Para onde foi**. No hint da
  categoria, "+ N outros · ver todos" abre a lista inteira ali mesmo (com rolagem). Não leva para
  Gastos de propósito: lá o filtro é pela data da compra e aqui pela fatura do mês - as parcelas de
  compras antigas sumiriam e o total não bateria. Vale também no link compartilhado. Só frontend;
  tsc, lint; componente visto no navegador em 375 px com dados fictícios (30, 9 e 3 itens).
- Bancos (27/12, pedido do Romulo): os cards viraram **lista** (`components/lista-contas.tsx`): padrão,
  demais correntes, dinheiro, investimentos, poupanças; inativas no fim. Tocar na linha abre o
  extrato; "Editar" à parte. "Desde / saldo inicial" saiu da lista (continua no Editar). Só frontend;
  tsc, lint; lista vista no navegador em 375 e 1280 com contas fictícias.
- Dinheiro no painel (27/12, pedido do Romulo): as contas Dinheiro JÁ entravam no saldo do dia a dia
  (v20), mas a tela não dizia. Quem tem conta Dinheiro vê "Saldo em contas e dinheiro hoje" e, abaixo,
  "contas R$ X · dinheiro R$ Y"; quem não tem, nada muda. Pílulas na ordem de Bancos. Meu mês: "Saldo
  em contas e dinheiro". Nenhum cálculo mudou. Só frontend; tsc e lint; não visto no navegador.
- Ajuste (27/12, Romulo): os textos dizem "contas **correntes**": "Saldo em contas correntes e dinheiro hoje" / "contas correntes R$ X · dinheiro R$ Y"; sem conta Dinheiro, "Saldo nas contas correntes". Vale no Painel e em Meu mês.
- "Dinheiro" virou **Carteira** nas telas (27/12, ideia do Romulo): tipo da conta em Bancos (no formulário, "Carteira (dinheiro em espécie)") e saldos do Painel e de Meu mês. Código, API e banco continuam `DINHEIRO`.
- Assinaturas (27/12, pedido do Romulo): os cards viraram **lista** (`components/lista-assinaturas.tsx`),
  pela próxima cobrança; pausadas/encerradas no fim. Tocar na linha abre a edição. O "até dd/mm" saiu
  da lista (continua na edição) e a fatura só aparece no desktop. Só frontend; tsc, lint; lista vista
  no navegador em 375 e 1280 com dados fictícios.

## v46 - conta Carteira para todos (27/12, pedido do Romulo)

- Migration `V14__carteira_para_todos.sql`: cria a conta "Carteira" (tipo DINHEIRO, saldo 0, data de
  hoje em São Paulo, não padrão) para quem não tem conta DINHEIRO. Quem já tem outra conta com o NOME
  "Carteira" fica de fora (nome é único por usuário). Só insere.
- Conta nova nasce com ela (`ContaService.criarCarteira`, chamado no cadastro) e "Zerar dados" também a
  recria. Quem não quiser pode excluir ou desativar; não volta sozinha. Conta no limite de 10.
- **Carteira sem uso** (`carteiraSemUso`: DINHEIRO, saldo inicial 0 e saldo 0) não atrapalha:
  não define o início do controle (senão contas anteriores ao cadastro dos bancos virariam
  "atrasadas"), a primeira conta de banco continua nascendo padrão, o convite para cadastrar contas
  continua no Painel/Meu mês/Bancos, e "Carteira R$ 0,00" não aparece no Painel nem em Meu mês (só em
  Bancos). `ContaRepository.inicioDoControle` saiu; a regra é `ContaService.inicioDoControle(List)`.
- Verificado: `mvn test` (+ `InicioDoControleTest`), tsc, lint; V14 e os serviços numa CÓPIA do banco local
  (`cartoes_teste`, apagada): 8 usuários com exatamente 1 conta DINHEIRO e a padrão intacta; cadastro,
  recadastro sem duplicar, 1º banco padrão, 2º não, saldo, zerar e excluir. Telas NÃO vistas no navegador.
- Local: V14 ainda não aplicada (entra ao reiniciar a API); backup em
  `cartoes-gestao-backups\cartoes_gestao-antes-V14-*.sql`. Deploy: backend primeiro.

- **Painel mais rápido (27/12, só frontend):** a página esperava `/api/faturas/atual` para só então pedir
  `dashboard` e `faturas` (duas idas em fila, tela em branco). Agora pede os dois SEM `mes` (o backend já
  assumia a fatura em aberto) e usa `competencia` da resposta como mês atual; a tela abre na hora com um
  esqueleto. Medido com a API local e 220 ms simulados por chamada: dados principais de ~850 para ~555 ms.
  No servidor cada chamada gasta 25-80 ms (144 compras): a latência até a VPS é o que pesa. Carteira
  zerada continua escondida: a checagem é na tela, sem consulta, e não afeta o tempo.

## v47 - Carteira obrigatória e sempre à vista (28/12, decisão do Romulo)

- Motivo: todo mundo usa dinheiro vivo; escondida, a pessoa acharia que não é para controlar. **Substitui
  o que a v46 diz sobre esconder a Carteira zerada e poder excluí-la.**
- Painel e Meu mês mostram a Carteira sempre, mesmo com R$ 0,00 (inclusive no convite de quem ainda não
  tem banco). `carteiraSemUso` continua valendo só para o início do controle, a conta padrão e o convite.
- `ContaService.unicaCarteira`: a única conta DINHEIRO ativa não pode ser excluída, desativada nem mudar
  de tipo (409); nome, cor, titular e saldo mudam à vontade. Uma segunda carteira pode sair. A tela de
  Bancos esconde Excluir/Ativa e trava o tipo.
- `V15__carteira_sempre_ativa.sql`: reativa a carteira de quem a desativou e cria para quem não tem
  (nome "Carteira (dinheiro em espécie)" se "Carteira" já é de outra conta).
- Verificado: `mvn test`, tsc, lint, regras e V15 numa cópia do banco (apagada), telas a 375 px.

- **Sem nome no topo (28/12, pedido do Romulo):** engrenagem ("Minha conta") no lugar do nome, no topo e no
  "Mais" do celular; a dica com o e-mail também saiu. Privacidade: a tela mostra valores e não deve dizer de
  quem são. Nome e e-mail seguem só em Minha conta; o link compartilhado (`/ver`) ainda diz "Painel de <nome>".
- Meu mês: o card de saldo perdeu a linha "hoje · N conta(s)…"; o "hoje" foi para o título.

## v48 - fim do link compartilhado (28/12, decisão do Romulo)

- Motivo: abria os gastos sem senha e não vencia; o app instalado em vários aparelhos já atende a família.
- Saíram: pacote `compartilhamento`, `/api/compartilhamentos`, `/api/publico/**` (SecurityConfig), a página
  `/ver`, o card de Minha conta e `somenteLeitura` do `PainelVisao`. `V16__remove_compartilhamentos.sql`
  apaga a tabela e os links: depois dela, a versão anterior do backend NÃO sobe (rollback pede restaurar backup).
- O gerador/hash de tokens virou `security/TokenLink` (usado em Manter conectado, confirmação e senha).
- Política de privacidade: "na engrenagem, no topo" e data 28/12. Se um dia voltar: só leitura COM prazo.
- Verificado: `mvn test`, tsc, lint; numa cópia do banco (apagada), V16 aplicada, rotas do link sem acesso
  (401) e "Zerar dados" ok; `/ver` = 404. Depois de apagar uma página, rodar `next typegen` antes do tsc.

- **Ícones nos botões de lançar (28/12):** `components/rotulo-acao.tsx` no lugar de "+"/"⇄" em Painel, Gastos,
  Meu mês e Bancos. Escolha do Romulo: seta vermelha reta para baixo = sai, verde reta para cima = entra (diagonal incomodou), azul = transferir;
  Cartão sem cor. Botões "+ Nova conta/categoria/assinatura/cartão" continuam com "+" (são cadastros).
  O mesmo ícone aparece ao lado do título do formulário que cada botão abre (`Modal icone=`, `IconeAcao`), também ao editar.
