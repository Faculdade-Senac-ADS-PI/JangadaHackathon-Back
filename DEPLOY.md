# Publicação (Railway)

```
Navegador ──► App (Vercel) ──► API Java (Railway) ──► Postgres (Railway)
```

A API é construída pelo `Dockerfile` e o Railway lê o `railway.json` (health check em `/api/v1/health/`).

## 1. Criar o projeto

1. No [Railway](https://railway.com): **New Project → Deploy from GitHub repo** e escolha o repositório do backend
   (`JangadaHackathon-Back`).
2. No mesmo projeto: **+ New → Database → PostgreSQL**.

## 2. Variáveis de ambiente (serviço da API)

| Variável | Valor | Obrigatória |
|---|---|---|
| `DATABASE_URL` | `${{Postgres.DATABASE_URL}}` (referência ao banco do projeto) | sim |
| `DB_SSLMODE` | `disable` na rede interna do Railway (`*.railway.internal`); `require` se usar a URL pública ou o Supabase | sim (veja nota) |
| `SECRET_KEY` | chave longa e aleatória: `openssl rand -hex 32` | sim |
| `CORS_ALLOWED_ORIGINS` | endereço do app, ex.: `https://caderneta.vercel.app` (várias separadas por vírgula) | sim |
| `API_DOCS_PUBLICAS` | `true` para abrir o Swagger em produção (padrão: fechado) | não |
| `FUSO` | fuso dos relatórios (padrão `America/Sao_Paulo`) | não |
| `THROTTLE_LOGIN`, `THROTTLE_PIN_CODIGO`... | limites de requisição (padrões em `application.yml`) | não |

> **`SECRET_KEY`** assina os tokens de login. Sem ela (ou com menos de 32 caracteres) a aplicação **não sobe**, de propósito.
>
> **`DB_SSLMODE`**: o padrão é `require`, que o Supabase exige. O Postgres do Railway acessado pela rede interna não usa SSL, então coloque `disable`.
>
> **`NUM_PROXIES`**: o perfil `prod` já assume 1 proxy (o do Railway) para ler o IP real do cliente nos limites de requisição.

## 3. Banco de dados

O Flyway cria todas as tabelas **no primeiro start**, em um banco **vazio**. Para recomeçar do zero:

```sql
drop schema public cascade;
create schema public;
```

## 4. Endereço público e app

1. No serviço da API: **Settings → Networking → Generate Domain**.
2. No app (Vercel), aponte a URL da API para `https://SEU-DOMINIO.up.railway.app/api/v1` e faça um novo deploy.
3. Confira: `https://SEU-DOMINIO.up.railway.app/api/v1/health/` deve responder `{"status":"ok"}`.

## 5. Dados de demonstração (apresentação)

Para a apresentação dá para criar a "Mercearia Exemplo" (código `DEMA22`) no banco publicado:

- Rodando uma vez com o argumento `--popular-demo` (e `--demo-pin=NNNN` para escolher o PIN; padrão `1234`).
  No Railway: crie um serviço temporário com o mesmo repositório e **Start Command**
  `java -jar app.jar --popular-demo --demo-pin=NNNN`, ou rode localmente apontando `DATABASE_URL` para o banco do Railway.
- `--remover-demo` apaga a loja demo e tudo o que ela tem.

A loja demo tem PIN conhecido: **remova depois da apresentação** se o banco for ficar aberto ao público.

## CI/CD

**CI** (`.github/workflows/ci.yml`): roda em todo PR para a `main` e em todo push na `main`.

| Job | O que valida |
|---|---|
| Testes e arquitetura | `./mvnw verify`: testes de domínio, de API (Postgres real) e de arquitetura (ArchUnit) |
| Imagem Docker sobe | constrói o `Dockerfile`, sobe a API em modo produção com um Postgres, espera o health check, cria uma loja, confere o Swagger fechado e o 401 em rota protegida |
| CI OK | resume os dois acima: é o único check a exigir |

O workflow `pr-titulo.yml` valida o título do PR (padrão semântico, veja [docs/versionamento.md](docs/versionamento.md)).

**CD**: o deploy é feito pelo próprio Railway a cada push na `main`. Para ele só publicar código que passou no CI:

1. **GitHub → Settings → Branches → Add rule** para `main`: *Require a pull request before merging* e *Require status checks to pass* (check **CI OK**).
2. **Railway → serviço da API → Settings → Deploy**: ative **Wait for CI**.

O **Dependabot** abre PRs semanais de atualização (Maven, GitHub Actions e imagem Docker).

## Dicas

- **Primeira resposta lenta**: a JVM leva alguns segundos para iniciar (~15 s). O health check espera até 120 s.
- **Memória**: o `Dockerfile` limita o heap (`-XX:MaxRAMPercentage=70`) para caber em planos pequenos.
- **Rodar a imagem localmente**: `docker build -t caderneta-api .` e
  `docker run -p 8000:8000 -e DATABASE_URL=... -e DB_SSLMODE=disable -e SECRET_KEY=... -e CORS_ALLOWED_ORIGINS=http://localhost:5173 caderneta-api`.
- Os contadores do limite de requisições ficam em memória: use **uma única instância** da API.
