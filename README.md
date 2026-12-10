# cartoes-gestao

Orçamento da casa - contas, receitas, despesas e cartões de crédito - SaaS multiusuário da
Romtech, chamado **Minhas finanças** (era "Romtech Cartões" até 21/11/2026; o nome mora em
`frontend/src/lib/marca.ts`). Pasta, repositórios e domínio mantêm o nome "cartões".
Ver [`HANDOFF.md`](HANDOFF.md) para o estado do projeto e [`DEPLOY.md`](DEPLOY.md) para produção.

## Stack

Mesma do Commander: Next.js 16 (React 19, Tailwind 4) · Spring Boot 3.3 (Java 21) +
Spring Data JPA + Flyway + JWT · PostgreSQL 17 · Docker + Traefik · GitHub Actions → GHCR.

```
cartoes-gestao/
├── docker-compose.yml        # Postgres (5433) + frontend containerizado (3001), dev local
├── backend/                  # API Spring Boot (porta 8081) - repositório gestao-cartoes
├── frontend/                 # Next.js - repositório próprio gestao-cartoes-web
└── deploy/vps/               # compose + .env de PRODUÇÃO (vão para /opt/cartoes na VPS)
```

Portas escolhidas para não brigar com o Commander rodando na mesma máquina (5432/8080/3000):
Postgres 5433, API 8081, frontend 3001.

## Rodando localmente

```bash
docker compose up -d postgres     # Postgres em localhost:5433
cd backend
mvn spring-boot:run               # Flyway cria o schema; API em localhost:8081
```

Frontend no Docker (sem hot reload; rebuild a cada mudança de código):

```bash
docker compose up -d --build frontend   # localhost:3001 - /api/* vai para o backend na máquina (8081)
```

Frontend com hot reload (pare o container antes - os dois usam a 3001):

```bash
cd frontend
npm install
npm run dev                       # localhost:3001 (a 3000 é do Commander) - /api/* vai para localhost:8081
```

- Swagger: http://localhost:8081/swagger-ui.html (faça `POST /api/auth/login` e cole o token em **Authorize**)
- Primeira conta: tela **Criar conta** (autocadastro aberto). Ela já nasce com 10 categorias padrão.

Testes das regras (fatura, sugestão, recorrência, orçamento): `cd backend && mvn test`.

## Regra de fatura

Fica em `backend/.../compra/RegraFatura.java`, sem dependência de framework:

- **Competência** de uma fatura = mês em que ela **vence** (desde a V4; antes era o mês do
  fechamento - a V4 moveu as parcelas dos cartões que vencem no mês seguinte ao fechamento).
- Compra **antes** do dia de fechamento → fatura que fecha naquele mês; **no dia ou depois** → a seguinte.
- A fatura vence no mesmo mês do fechamento se `diaVencimento > diaFechamento`; senão, no mês seguinte.
- Dia de fechamento/vencimento além do fim do mês (29, 30, 31) vira o último dia do mês.
- Valor das parcelas em centavos inteiros; a sobra vai para a 1ª (a soma bate sempre).
- **Fechamento antecipado** (fim de semana/feriado) não é calculado: no lançamento dá para
  trocar o mês da 1ª parcela na mão (`primeiraFatura`). Cada compra guarda a fatura em que
  caiu, então mudar o dia de fechamento do cartão não mexe no histórico.

## Sugestão de categoria

`backend/.../categoria/RegraSugestao.java` (sem dependência de framework, com testes). Ao
digitar a descrição, a tela de lançamento preenche a categoria, nesta ordem:

1. **Histórico do usuário** - compras com a mesma descrição normalizada (sem acento,
   maiúsculas, números longos e prefixos como `MP *`, `PAG*`); senão, com a mesma primeira
   palavra. Vence a categoria mais usada; empate, a mais recente. Corrigiu uma vez, aprende.
2. **Palavras-chave padrão** (lista no próprio arquivo), casadas pelo NOME da categoria do
   usuário. A ordem da lista é a prioridade ("amazon prime" antes de "amazon", "mercado livre"
   antes de "mercado", "uber eats" antes de "uber").
3. **Outros**, se existir; senão fica sem categoria.

Escolheu a categoria na mão, a sugestão para de mexer. Sem tela de edição das palavras-chave
(decisão do Romulo) - para mudar, edite a lista no `RegraSugestao`.

## Lançamentos recorrentes

Assinaturas e anuidades (`backend/.../recorrencia/`, tela **Recorrentes**):

- A recorrência **gera uma compra comum** quando chega a data da cobrança. Daí em diante a
  compra é independente: entra em faturas/painel/limite e pode ser editada (valor diferente
  num mês, por exemplo). Compra gerada tem `recorrencia_id` e aparece com "↻ recorrente".
- Geração: ao subir a aplicação e todo dia às 00:05 (`GeradorRecorrencias`), e na hora ao
  criar/editar. Próxima cobrança no passado → gera todas até hoje (cadastro retroativo).
  Linha travada na geração + índice único `(recorrencia_id, data_compra)`: não duplica.
- Mensal ou anual; parcelas por cobrança (anuidade "R$ 480 em 12x" = valor 480, 12 parcelas).
  Dia 31 vira o último dia do mês e volta a 31 no mês seguinte (`RegraRecorrencia`, com testes).
- Cobranças futuras aparecem como **previsão**: barra listrada no gráfico do painel
  (`previstoRecorrente`) e linhas listradas "previsto" na tela de Faturas (`previstos` /
  `totalPrevisto` de cada fatura). Não entram no total da fatura nem no limite comprometido.
  As duas telas usam a mesma conta (`RegraRecorrencia.previstas`).
- Editar muda só as próximas cobranças. Pausar/data de fim param a geração. Excluir mantém
  as compras já geradas. Cartão com recorrência não pode ser excluído.

## Orçamento (contas, receitas, despesas, faturas)

Tela **Orçamento** (o mês: previsto x realizado), **Contas** (saldo + extrato + ajuste),
**Contas fixas**. Backend em `conta/`, `movimento/`, `orcamento/`; migration `V4__orcamento.sql`.

- **Contas**: saldo **calculado** = saldo inicial + recebidos − pagos − faturas pagas ±
  transferências + ajustes, só do que aconteceu a partir da data do saldo inicial (pela data
  do PAGAMENTO, não do vencimento). Uma conta **padrão** (a primeira nasce padrão) vem
  pré-escolhida em pagamentos e Pix/débito. Com histórico, a conta só pode ser desativada.
- **Movimentos** = receitas e despesas de conta ("movimentos" para não confundir com a tela
  Lançamentos, que é do cartão). **Avulso** (Pix, débito, depósito)
  entra no saldo na própria data, sem "Paguei"/"Recebi" (data futura = agendado: entra no
  saldo quando chegar o dia; não conta no realizado do mês antes disso). Só os meses de
  **conta fixa** nascem pendentes (`pago_em` vazio) e esperam o "Paguei"/"Recebi", que grava
  data, valor (corrigível) e conta. Transferências já eram instantâneas.
- **Contas fixas** geram o movimento PENDENTE do mês atual e do seguinte (ao subir, todo dia
  00:10 e ao abrir a tela do mês). Cada mês é gerado **uma vez só** (`gerado_ate`): excluir
  "a luz deste mês" não a faz voltar. Editar a fixa atualiza os pendentes do mês atual em
  diante; pausar/encerrar apaga os pendentes depois do último mês válido; reativar volta do
  mês atual (não cria os meses pausados como atrasados). Regras em `RegraOrcamento` (testes).
- **Fatura de cartão** vira despesa no mês do VENCIMENTO: o total continua calculado das
  parcelas; só o **pagamento** é gravado (`pagamentos_fatura`, um por cartão e mês). Conta
  sugerida = conta de pagamento do cartão, senão a padrão.
- **Sem dupla contagem**: saldo/orçamento usam a FATURA; a análise por categoria (painel)
  usa as COMPRAS. Categorias têm `tipo` DESPESA/RECEITA (nome único por tipo); compra de
  cartão só aceita despesa.
- **Atrasado** = venceu e não foi pago, só a partir do **início do controle** (menor data de
  saldo inicial). O que venceu antes disso aparece como "Venceu" e não pesa em nada.
- **Saldo previsto no fim do mês** = saldo das contas no último dia + pendentes (receitas
  − despesas − faturas sem pagamento) que vencem do início do controle até o fim do mês.
- **Só contas correntes**: saldo de hoje e previsto do orçamento somam só as contas do dia a
  dia (tipo Corrente e Dinheiro). Poupança e **Investimento** são reserva e ficam fora (no
  painel, em "Demais contas"); aporte e resgate são transferências.
- **Fixas no cartão**: compra ou recorrência marcada como "Despesa fixa" (seguro, assinaturas)
  aparece no Orçamento numa lista própria, só para ver - sem "Paguei" e sem somar de novo
  (o valor já está na fatura). Marcar a recorrência vale também para as cobranças já
  geradas; nos meses à frente entram as cobranças previstas. **Custo fixo do mês** = despesas
  mensais da conta (contas fixas) + fixas no cartão; não mexe em "Despesas + faturas" nem no
  saldo previsto.
- **Transferência** e **ajuste de saldo** ("o banco diz X": grava a diferença) entram no
  saldo e no extrato, nunca no orçamento.

## Sessão e "Manter conectado"

Mesmo controle do Commander/condomínio, com uma opção a mais por ser de uso pessoal
(`frontend/src/lib/session.ts`, `use-renovacao-sessao.ts`; `backend/.../auth/`):

- **Token de acesso de 15 min** (`jwt.expiracao-ms`), renovado em `POST /api/auth/renovar`
  enquanto há atividade real na tela (no máximo a cada 3 min). `Sessao.token` (o do login)
  fica estável; o token que vai ao servidor é guardado à parte e resolvido em `chamar`.
- **Login normal**: tudo em `sessionStorage` - fechar o navegador ou 15 min sem uso desloga.
- **"Manter conectado"** (caixa no login, desmarcada por padrão): tudo em `localStorage` + um
  **token de aparelho** de 30 dias desde o último uso (`aparelhos_conectados`, só o SHA-256).
  Token de acesso vencido → `POST /api/auth/aparelho/renovar` troca o de aparelho por um novo
  (no hook e no 401 de qualquer chamada, que é repetida uma vez). O token de aparelho NÃO
  serve como JWT. Sem rede, não desloga; aparelho recusado (desconectado/vencido), desloga.
- **Sair** num aparelho conectado apaga o registro no servidor (`/api/auth/aparelho/sair`).
  **Minha conta → Aparelhos conectados** lista e desconecta um ou todos. **Trocar a senha
  desconecta todos** (este aparelho segue logado até a inatividade). Máx. 20 por usuário.

## Compartilhar o painel (link somente leitura)

Em **Minha conta → Compartilhar painel** o usuário cria links com nome ("Esposa") para
alguém ver o painel **sem login e sem alterar nada** (`backend/.../compartilhamento/`,
página `frontend/src/app/ver`).

- Link: `https://<site>/ver#<token>`. O token (256 bits aleatórios, base64url) vai **depois
  do `#`**: o navegador não manda o fragmento ao servidor, então ele não cai em log de
  acesso. A página lê o fragmento e manda o token no header `X-Painel-Token`.
- O banco guarda só o **SHA-256** do token. Por isso o link aparece uma única vez, na
  criação; perdeu = revoga e cria outro. Revogar apaga a linha e corta o acesso na hora.
- `/api/publico/painel/{info,dashboard,faturas}`: só GET, só o que o painel mostra (as
  faturas servem ao hint das categorias). Token inválido/revogado = 404. O token do link
  não serve como JWT na API privada. Um link só por usuário (passa para quem quiser; se vazar, revoga e cria outro).
- Página `/ver` com `noindex` e `no-referrer`; sem menu nem links para telas logadas.

## API

| Método | Caminho | |
|---|---|---|
| POST | `/api/auth/cadastro`, `/api/auth/login` | públicos; devolvem o token |
| POST | `/api/auth/renovar`, `/api/auth/trocar-senha` | trocar senha desconecta os aparelhos |
| POST | `/api/auth/aparelho/renovar`, `/api/auth/aparelho/sair` | públicos; token de aparelho no corpo |
| GET/DELETE | `/api/auth/aparelhos`, `DELETE /api/auth/aparelhos/{id}` | aparelhos com "Manter conectado" |
| POST | `/api/auth/esqueci-senha`, `/api/auth/redefinir-senha` | públicos; "Esqueci minha senha" (sempre 204 no pedido; link de 30 min, uso único, máx. 3 por hora) |
| POST | `/api/auth/confirmar-email`, `/api/auth/reenviar-confirmacao` | públicos; o cadastro não loga, manda link (24 h, uso único, máx. 3 por hora); login sem confirmar = 403 `Email Not Confirmed` |
| GET | `/api/assinatura` | plano anual: prazo, preço, Pix copia e cola + QR (txid = código MF00012) e WhatsApp; liberado com acesso vencido |
| GET | `/api/admin/usuarios` | só admin (`usuarios.admin`, conferido no banco; 403 para os demais): contas com situação, prazo e contagens - nada financeiro |
| PUT / POST | `/api/admin/usuarios/{id}/acesso`, `/mais-um-ano`, `/confirmar-email`, `/reenviar-confirmacao`, `/bloquear`, `/desbloquear`, `/excluir` | só admin; excluir pede `{"email"}` da conta; não age na própria conta nem em admin |
| GET/POST/PUT/DELETE | `/api/cartoes`, `/api/categorias` | CRUD do usuário logado |
| GET | `/api/cartoes/proximas-faturas` | gráfico do card de cada cartão: parcelas das próximas faturas (até 12 meses) + recorrentes previstos; `fixo` = parte de despesas fixas |
| GET | `/api/categorias/sugestao?descricao=` | categoria sugerida (ver abaixo) |
| GET | `/api/compras?cartaoId&categoriaId&busca&emAberto&fixas&de&ate&pagina` | 30 por página; `de`/`ate` = data da COMPRA (yyyy-mm-dd, inclusive) |
| GET | `/api/lancamentos?tipo&cartaoId&categoriaId&busca&emAberto&de&ate&pagina` | tela Lançamentos: compras (CARTAO) + despesas avulsas (DEBITO) + transferências (TRANSFERENCIA), mais recentes primeiro, 30 por página. Cartão/`emAberto` → só compras; categoria → sem transferências |
| GET | `/api/dashboard/receitas-despesas` | painel, gráfico "Receitas x Despesas": por mês (desde o início do controle, até 5 atrás e 3 à frente) receitas, fixas, faturas, débito/Pix e guardado, cada um `{realizado, previsto}`; só contas do dia a dia |
| GET | `/api/compras/previsao-fatura?cartaoId&dataCompra` | "em qual fatura cai?" |
| POST/PUT/DELETE | `/api/compras` | gera/regera as parcelas |
| GET/POST/PUT/DELETE | `/api/recorrencias` | assinaturas/anuidades; POST/PUT já geram as cobranças vencidas |
| GET/POST/PUT/DELETE | `/api/contas` | com o saldo de hoje; `GET /{id}/extrato?mes=`, `POST /{id}/ajustes` |
| POST/DELETE | `/api/transferencias`, `DELETE /api/ajustes/{id}` | |
| POST/PUT/DELETE | `/api/movimentos` | `POST/DELETE /{id}/pagamento` = Paguei/Recebi e desfazer (desfazer só em conta fixa) |
| GET/POST/PUT/DELETE | `/api/contas-fixas` | receitas/despesas mensais |
| GET | `/api/dashboard/recentes?dias=7` | painel "Últimos 7 dias": compras, receitas/despesas pagas, faturas pagas, transferências (1-31 dias) |
| GET | `/api/orcamento?mes=2026-12` | tela do mês (gera as contas fixas pendentes antes) |
| GET | `/api/orcamento/painel` | cards do painel: despesas mensais do mês de hoje e "Já devo em" do seguinte |
| POST/DELETE | `/api/orcamento/faturas/{cartaoId}/{mes}/pagamento` | pagar fatura / desfazer |
| GET/POST/DELETE | `/api/compartilhamentos` | links do painel; o POST devolve o token uma única vez |
| GET | `/api/publico/painel/{info,dashboard,faturas}` | **sem login**, header `X-Painel-Token` |
| GET | `/api/faturas?mes=2026-12` | uma fatura por cartão, com os itens (`fixa` por item e `totalFixo`: despesas fixas, para o "Ocultar fixos") |
| GET | `/api/dashboard?mes=2026-12` | totais, limites, categorias, série de 13 meses |

Toda tabela de domínio tem `usuario_id` e toda consulta filtra pelo usuário do token.
