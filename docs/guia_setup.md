# Guia de Setup

Como montar o ambiente de desenvolvimento do backend (Java).

## 1. O que instalar

| Ferramenta | Versão | Para quê |
|---|---|---|
| **JDK** | 25 | compilar e rodar a API (ex.: Microsoft Build of OpenJDK ou Eclipse Temurin) |
| **Docker Desktop** | recente | Postgres local e testes (Testcontainers) |
| Git | qualquer | versionamento |

Não precisa instalar Maven: o projeto traz o **Maven Wrapper** (`mvnw`), que baixa a versão certa sozinho.

Confira:

```powershell
java -version     # deve mostrar 25
docker --version
```

> No Windows, abra o **Docker Desktop** e espere ele ficar "Running" antes de continuar.

## 2. Subir o banco

Na pasta `backend`:

```powershell
docker compose up -d
```

Isso cria um Postgres 16 em `localhost:5432` (banco, usuário e senha: `caderneta`).
Para desligar: `docker compose down` (os dados ficam guardados) ou `docker compose down -v` (apaga tudo).

## 3. Rodar a API

```powershell
.\mvnw spring-boot:run          # PowerShell
./mvnw spring-boot:run          # Linux, Mac, Git Bash
```

Na primeira vez o Maven baixa as dependências (alguns minutos). Quando aparecer
`Started CadernetaApiApplication`, a API está em <http://localhost:8000>.

O Flyway cria as tabelas sozinho na primeira execução.

- Swagger (testar os endpoints no navegador): <http://localhost:8000/api/docs/>
- Health check: <http://localhost:8000/api/v1/health/>

### Testar rápido pelo terminal

```powershell
# cria uma loja (guarde o "codigo" e o "access" da resposta)
curl -X POST http://localhost:8000/api/v1/auth/lojas -H "Content-Type: application/json" -d '{\"pin\":\"1234\",\"nome\":\"Mercearia da Ana\"}'
```

No Swagger, clique em **Authorize** e cole o `access`.

### Loja de demonstração

Para ter dados prontos (a "Mercearia Exemplo"; código `DEMA22`, PIN `1234`):

```powershell
.\mvnw spring-boot:run "-Dspring-boot.run.arguments=--popular-demo"
```

Para escolher outro PIN: `--popular-demo --demo-pin=987654`. Para apagar a loja demo: `--remover-demo`.
Pode rodar `--popular-demo` várias vezes: se a loja já existe, nada é duplicado.

### Outra porta

```powershell
$env:PORT=8080; .\mvnw spring-boot:run      # PowerShell
PORT=8080 ./mvnw spring-boot:run            # Git Bash
```

## 4. Ligar com o frontend

O frontend precisa apontar para `http://localhost:8000/api/v1`. A API aceita as origens
`http://localhost:5173` e `http://127.0.0.1:5173` (CORS) por padrão; para outra origem use
`CORS_ALLOWED_ORIGINS`, ou `CORS_LIBERAR_TUDO=true` só no seu PC.

## 5. Testes

```powershell
.\mvnw verify
```

Os testes sobem um Postgres próprio em Docker, então o Docker precisa estar ligado. Na primeira vez a imagem
`postgres:16` é baixada. Um relatório fica em `target/surefire-reports/`.

| Tipo | Onde | O que cobre |
|---|---|---|
| Domínio (Java puro) | `lancamentos/dominio`, `relatorios/dominio`, `assistente/dominio` | FIFO, saldo, resumo do mês, assistente |
| API (Testcontainers + MockMvc) | `lojas`, `clientes`, `lancamentos`, `relatorios`, `assistente`, `demo`, `core` | criar loja, login, isolamento entre lojas, fluxo fiado → pagamento → saldo, validações |
| Arquitetura (ArchUnit) | `ArquiteturaTest` | regra de dependência entre as camadas |

Rodar só uma classe: `.\mvnw test "-Dtest=SituacoesTest"`.

## 6. Configuração

As configurações ficam em `src/main/resources/application.yml` e podem ser trocadas por variáveis de ambiente
(lista completa no [.env.example](../.env.example)). Há três perfis:

| Perfil | Quando | Banco |
|---|---|---|
| `dev` | padrão, no seu PC | Postgres do `docker-compose.yml` |
| `test` | nos testes | Postgres do Testcontainers |
| `prod` | no servidor (o Dockerfile ativa) | `DATABASE_URL` |

## Problemas comuns

| Problema | Solução |
|---|---|
| `Connection refused` na porta 5432 | O Docker/Postgres não está ligado: `docker compose up -d` |
| Testes falham com erro do Docker | Abra o Docker Desktop e espere iniciar |
| `release version 25 not supported` | O JDK não é o 25: confira `java -version` e a variável `JAVA_HOME` |
| Porta 8000 ocupada | Use `PORT=8080` (veja acima) |
| `429` no login durante os testes manuais | Limite de tentativas: espere um minuto (ou aumente `THROTTLE_LOGIN` no seu PC) |
| `mvnw: Permission denied` (Linux/Mac) | `chmod +x mvnw` |
