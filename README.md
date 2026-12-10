# Caderneta API

Backend da **Caderneta**, um caderno de fiado digital para mercearias e pequeno comércio informal.
Hackathon Jangada Senac 2026.2, tema T1: *Digitalização do pequeno negócio*.

## A ideia

O dono da mercearia anota quem levou fiado no caderno de papel e perde dinheiro porque esquece, erra a conta
ou não sabe a quem cobrar primeiro. A Caderneta troca o caderno por um app simples (PWA, no celular), pensado
para quem tem pouca escolaridade: poucos botões, valores em reais, frases curtas.

Este repositório é a **API**. O app (frontend) mora em outro repositório e conversa com ela por HTTP/JSON.

- **Fiado**: o cliente levou e ficou devendo.
- **Pagamento**: o cliente pagou. Os pagamentos abatem os fiados **mais antigos primeiro** (FIFO).
- **À vista**: venda paga na hora, sem cliente.
- **Assistente**: regras simples (sem IA) que dizem *quem cobrar hoje* e *por quê*, em português claro.

O servidor é a **fonte única de verdade**: o app é sempre online (não há sincronização offline).

## Stack

| | |
|---|---|
| Linguagem | Java 25 |
| Framework | Spring Boot 4.2 (Web MVC, Data JPA, Security + OAuth2 Resource Server) |
| Banco | PostgreSQL 16, migrações com Flyway |
| Autenticação | Código da loja (6 caracteres) + PIN (4 a 6 números, BCrypt); JWT (acesso 60 min, renovação 7 dias) |
| Documentação | Swagger UI (springdoc) em `/api/docs/` |
| Testes | JUnit 5, Testcontainers (Postgres real), MockMvc, ArchUnit |
| Hospedagem | Railway (Docker) |

## Como rodar

Precisa de **JDK 25** e **Docker**. O Maven vem junto (`mvnw`). Detalhes em [docs/guia_setup.md](docs/guia_setup.md).

```powershell
docker compose up -d                 # Postgres local
.\mvnw spring-boot:run               # API em http://localhost:8000
```

- Swagger: <http://localhost:8000/api/docs/>
- Health: <http://localhost:8000/api/v1/health/>

Loja de demonstração (a "Mercearia Exemplo", com Dona Maria, Seu Zé da Oficina, Carla, Pedrinho, Tia Lúcia e
as vendas à vista dos últimos 40 dias), código `DEMA22` e PIN `1234`:

```powershell
.\mvnw spring-boot:run "-Dspring-boot.run.arguments=--popular-demo"
.\mvnw spring-boot:run "-Dspring-boot.run.arguments=--remover-demo"
```

Testes (com o Docker ligado):

```powershell
.\mvnw verify
```

## Endpoints

Base: `/api/v1`. JSON em `snake_case`. **Valores em centavos** (inteiros). Datas em ISO-8601 (`2026-12-07T15:30:00Z`).
Tudo, exceto `health` e `auth`, exige `Authorization: Bearer <access>` e só enxerga a **loja do token**
(dado de outra loja responde 404).

| Método e rota | O que faz |
|---|---|
| `GET /health/` | saúde do servidor |
| `POST /auth/lojas` | cria a loja: `{pin, nome?, pix?}` → `{codigo, nome, pix, access, refresh}` (201) |
| `POST /auth/login` | `{codigo, pin}` → `{codigo, nome, pix, access, refresh}` |
| `POST /auth/refresh` | `{refresh}` → `{access, refresh}` (o refresh antigo deixa de valer) |
| `GET /loja` | `{codigo, nome, pix, criado_em}` |
| `PUT /loja` | troca `nome` e/ou `pix` (campo não enviado fica como está) |
| `GET /clientes` | lista com `saldo` e `desde` (fiado mais antigo ainda em aberto) |
| `POST /clientes` | `{nome, telefone?}` (201) |
| `GET /clientes/{id}` | um cliente, com saldo |
| `PUT /clientes/{id}` | troca `nome` e/ou `telefone` |
| `DELETE /clientes/{id}` | apaga o cliente (204) |
| `GET /clientes/{id}/lancamentos` | extrato: `{cliente_id, saldo, desde, lancamentos[]}`, mais recente primeiro |
| `GET /produtos` | tabela de preços: `[{id, nome, variante, preco}]`, em ordem de nome e variante |
| `POST /produtos` | `{nome, variante?, preco}` (201). Mesmo nome e variante de novo: 409 |
| `PUT /produtos/{id}` | troca `nome`, `variante` e/ou `preco` |
| `DELETE /produtos/{id}` | tira o produto da tabela (204) |
| `POST /produtos/importar` | `{itens: [{nome, variante?, preco}]}` (até 1000): cria os novos e troca o preço dos que já existem; tudo ou nada |
| `POST /lancamentos` | `{tipo: fiado\|pagamento\|avista, valor, cliente_id?, descricao?, data?}` (201) |
| `DELETE /lancamentos/{id}` | desfaz o lançamento (204) |
| `GET /relatorios/mes?ano=&mes=` | totais, a receber, taxa de recuperação, dias médios e dias com movimento |
| `GET /assistente/insights` | quem cobrar hoje, risco por cliente e resumo do mês, cada um com o porquê |

Erros sempre no formato `{"erro": true, "status_code": 400, "mensagem": "...", "detalhes": {...}}`.

### Regras de lançamento

- `valor`: inteiro em centavos, de 1 a 100 000 000 (R$ 1 milhão). `descricao`: até 100 caracteres.
- `fiado` e `pagamento` exigem `cliente_id`; `avista` não pode ter cliente.
- `data` é opcional (padrão: agora).
- Pagamento maior que a dívida deixa o `saldo` negativo (o cliente pagou a mais).

### Assistente (regras fixas)

| Risco | Quando |
|---|---|
| `cobrar_ja` | deve há 30 dias ou mais; ou há 15 dias ou mais e costuma levar 20 dias ou mais para pagar |
| `atencao` | deve há 15 dias ou mais; ou há 7 dias ou mais e (costuma demorar, ou deve R$ 200 ou mais sem nunca ter pago) |
| `bom_pagador` | o resto |

A `prioridade` (0 a 100) soma valor (até 40), idade da dívida (até 40) e histórico de pagamento (até 20).
"Quem cobrar hoje" traz até 5 clientes, do mais prioritário ao menos.

## Segurança

- PIN guardado com BCrypt; JWT assinado com `SECRET_KEY` (obrigatória em produção).
- Limite de requisições: login (5/min por IP), cadastro de loja, renovação de token e tentativas de PIN por código.
- CORS só para as origens de `CORS_ALLOWED_ORIGINS`; cabeçalhos de segurança (HSTS, X-Frame-Options etc.).
- Swagger fechado em produção (`API_DOCS_PUBLICAS=true` para abrir).

## Documentação

- [docs/arquitetura.md](docs/arquitetura.md): módulos, camadas e decisões
- [docs/guia_setup.md](docs/guia_setup.md): montar o ambiente
- [docs/versionamento.md](docs/versionamento.md): SemVer e Conventional Commits
- [DEPLOY.md](DEPLOY.md): publicar no Railway
- [CHANGELOG.md](CHANGELOG.md): histórico de versões
- [.env.example](.env.example): variáveis de ambiente

> A primeira versão deste backend (Node + Express + SQLite, offline-first com `/sync`) ficou no histórico do
> Git. A versão 2.0.0 é a reescrita em Java.
