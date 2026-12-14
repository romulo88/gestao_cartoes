# Deploy

Mesma VPS e mesmo Traefik do Commander, em **projeto Compose separado** (`/opt/cartoes`):
banco, volumes e deploys independentes.

```
navegador ──HTTPS──> Traefik ──> romtechsolucoes.com.br/minhasfinancas ──> cartoes-web (Next, 3000)
                                                                       │ /api/* (rede interna)
                                                                       v
                                                         cartoes-backend (Spring, 8081)
                                                                       │
                                                                  cartoes-db (Postgres)
```

- Só o `cartoes-web` entra na rede do Traefik. Backend e banco ficam na rede interna do projeto.
- Serviços com prefixo `cartoes-` **de propósito**: na rede compartilhada do Traefik, um serviço
  chamado `backend` poderia ser resolvido pelo DNS do Docker no lugar do backend do Commander
  (e vice-versa).
- Sem Swagger público. Para usar em produção: túnel SSH até o container `cartoes-backend`.

## Primeira vez (uma vez só)

1. **DNS**: nada a fazer - usa o domínio raiz do Commander (`romtechsolucoes.com.br/minhasfinancas`).
2. **GitHub**: criar os repositórios `romulo88/gestao-cartoes` (raiz do projeto, `frontend/`
   ignorado) e `romulo88/gestao-cartoes-web` (pasta `frontend/` com git próprio) - mesmo
   esquema do Commander. Em cada um, os secrets `VPS_HOST`, `VPS_USER` (`deploy`) e
   `VPS_SSH_KEY` (pode ser a mesma chave de deploy do Commander).
3. **VPS**:
   ```bash
   mkdir -p /opt/cartoes && chown deploy:deploy /opt/cartoes   # como root (o deploy nao tem sudo sem senha)
   # copiar deploy/vps/docker-compose.yml e deploy/vps/.env.example (como .env) para /opt/cartoes
   cd /opt/cartoes
   openssl rand -base64 48   # usar em DB_PASSWORD
   openssl rand -base64 48   # usar em JWT_SECRET
   nano .env && chmod 600 .env
   docker network ls         # achar a rede do Traefik -> TRAEFIK_NETWORK no .env
   ```
4. **Conferir os labels do Traefik** em `/opt/cartoes/docker-compose.yml` contra os do
   `/opt/condominio/docker-compose.yml`: nome do entrypoint HTTPS (`websecure`) e do
   certresolver (`le`) têm que ser **os mesmos** que o Commander usa.
5. Push na `main` dos dois repositórios: primeiro `gestao-cartoes` (backend), depois
   `gestao-cartoes-web`. O smoke test do backend só fica verde depois que o frontend estiver
   no ar (ele testa a API pelo proxy do frontend) - na primeira vez, rode o workflow do
   backend de novo pelo botão *Run workflow* depois do frontend publicado.

## Como o deploy acontece

Push na `main` → GitHub Actions → build da imagem → GHCR → SSH na VPS → `docker compose pull`
+ `up -d` do serviço → espera o healthcheck → teste pelo domínio público.

| Repositório | Serviço | Imagem |
|---|---|---|
| `gestao-cartoes` | `cartoes-backend` | `ghcr.io/romulo88/gestao-cartoes-backend` |
| `gestao-cartoes-web` | `cartoes-web` | `ghcr.io/romulo88/gestao-cartoes-web` |

Os workflows usam o mesmo `flock /tmp/condominio-deploy.lock` do Commander: os quatro
deploys da VPS entram numa fila única e nunca rodam `compose up` ao mesmo tempo.

## E-mail (Esqueci minha senha)

O backend manda e-mail pelo **mesmo SMTP do Commander**. Na VPS, em `/opt/cartoes/.env`, copiar
os valores de `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME` e `MAIL_PASSWORD` do `/opt/condominio/.env`
(e, se quiser, `MAIL_FROM`), e garantir que o `/opt/cartoes/docker-compose.yml` repassa essas
variáveis ao `cartoes-backend` (ver `deploy/vps/docker-compose.yml`). Depois:
`docker compose up -d --force-recreate cartoes-backend`. Sem elas o sistema funciona, mas o
e-mail não sai (aviso "E-mail não enviado" no log). O link aponta para
`https://romtechsolucoes.com.br/minhasfinancas` (mudar com `APP_URL_PUBLICA`).

## Administração e plano anual (v33)

A V11 acrescenta `admin`, `bloqueado_em` e `acesso_ate` em `usuarios`. As contas que já existem
ficam **sem prazo**; as novas ganham 15 dias grátis. O admin é ligado **à mão, uma vez** (o e-mail
não fica no código). Depois do deploy do backend:

```bash
cd /opt/cartoes
docker compose exec -T cartoes-db psql -U cartoes -d cartoes_gestao \
  -c "update usuarios set admin = true where lower(email) = lower('SEU-EMAIL-AQUI');"
```

Sair e entrar de novo no sistema para o menu **Administração** aparecer.

Pix e WhatsApp da tela de renovação têm default no `application.yml` (preço 39,90, chave = CNPJ
da Romtech, Belo Horizonte, WhatsApp da Romtech). Para trocar sem novo deploy: `PLANO_PRECO`,
`PIX_CHAVE`, `PIX_NOME`, `PIX_CIDADE`, `WHATSAPP_ROMTECH` no `.env` + repassar no compose.

## Confirmação de e-mail (v34)

A V12 marca todas as contas existentes como confirmadas; só as novas precisam abrir o link. Nada
para configurar além do SMTP (o mesmo do "Esqueci minha senha"). Deploy: **backend primeiro** -
o front novo espera o cadastro sem sessão. Backup do banco da VPS antes, como sempre.

## Importar fatura em PDF (v39)

A tela Cartões ganha **Importar fatura**: a API do Claude (Anthropic) lê o PDF e monta a lista de
compras para revisar. Precisa de uma **chave da API** da Anthropic (console.anthropic.com → API
Keys, com crédito na conta). Na VPS:

1. Em `/opt/cartoes/.env`: `ANTHROPIC_API_KEY=sk-ant-...` (só você digita; nunca no repositório).
2. No `/opt/cartoes/docker-compose.yml`, repassar ao `cartoes-backend` as linhas
   `ANTHROPIC_API_KEY`, `IA_MODELO` e `IA_IMPORTACOES_POR_DIA` (ver `deploy/vps/docker-compose.yml`).
3. `docker compose up -d --force-recreate cartoes-backend`.

Sem a chave tudo funciona e o botão simplesmente não aparece. `IA_MODELO` (padrão
`claude-opus-5-5`) troca o modelo sem deploy; `IA_IMPORTACOES_POR_DIA` (padrão 10) limita as
leituras por usuário em 24 h. O log registra só tamanho, nº de linhas e tokens - nunca o conteúdo.
Deploy: **backend primeiro** (o front chama `/api/cartoes/importar-fatura/disponivel`).

## Pegadinha do BACKEND_URL (a mesma do Commander)

O destino do proxy `/api/*` é gravado no **build** do Next. Em produção entra como build-arg
`BACKEND_URL=http://cartoes-backend:8081` (workflow do frontend). Mudar isso exige rebuild
da imagem, não só recriar o container.

## Runbook

```bash
ssh deploy@<ip-da-vps>
cd /opt/cartoes
docker compose ps
docker compose logs -f cartoes-backend
docker compose exec -T cartoes-db pg_dump -U cartoes cartoes_gestao | gzip > backup-$(date +%F).sql.gz
```

Voltar versão: trocar `:latest` pela tag do SHA no compose e `docker compose up -d <serviço>`.
