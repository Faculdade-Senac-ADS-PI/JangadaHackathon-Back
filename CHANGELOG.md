# Changelog

Todas as mudanças relevantes do projeto ficam aqui. O formato segue o
[Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e o projeto segue o
[Versionamento Semântico](https://semver.org/lang/pt-BR/) (veja [docs/versionamento.md](docs/versionamento.md)).

## [Não lançado]

### Adicionado
- Tabela de preços (`/produtos`, migração `V2__produtos.sql`): produtos com variante (Arroz 1 kg, Arroz 5 kg)
  e preço em centavos, editável, com importação em lote de planilha (`POST /produtos/importar`).
- A loja de demonstração ganha uma tabela de preços de exemplo (também quando a demo já existia).

## [2.0.0] - 2026-12-08

Reescrita do backend de Node (Express + SQLite) para Java (Spring Boot). **Contrato novo**: o app deixa de ser
offline-first e o servidor passa a ser a fonte única de verdade. A versão 1.x (Node) fica no histórico do Git.

### Adicionado
- Backend em Java 25 + Spring Boot 4.2, com PostgreSQL e Flyway (`V1__esquema.sql`).
- Autenticação da loja por **código + PIN** (BCrypt) com JWT (acesso 60 min, renovação 7 dias com rotação):
  `POST /auth/lojas`, `POST /auth/login`, `POST /auth/refresh`.
- `GET/PUT /loja` (nome e chave Pix).
- Clientes (`/clientes`) com saldo e "desde quando" na listagem.
- Lançamentos (`POST /lancamentos`, `GET /clientes/{id}/lancamentos`, `DELETE /lancamentos/{id}`) em Clean
  Architecture, com a regra FIFO (pagamentos abatem os fiados mais antigos primeiro).
- Relatório do mês (`GET /relatorios/mes`): totais, a receber, taxa de recuperação, dias médios e dias com movimento.
- Assistente (`GET /assistente/insights`): quem cobrar hoje, risco por cliente (`bom_pagador`, `atencao`,
  `cobrar_ja`) e resumo do mês, cada item com o porquê em uma frase curta. Regras fixas, sem IA.
- Comando de demonstração (`--popular-demo`, `--remover-demo`): loja "Mercearia Exemplo" (código `DEMA22`).
- Isolamento por loja em todas as rotas de dados.
- Segurança: CORS por `CORS_ALLOWED_ORIGINS`, cabeçalhos de segurança, limite de requisições (login, cadastro,
  renovação e PIN por código), erro padrão `{erro, status_code, mensagem, detalhes}`, JSON em `snake_case`.
- Swagger em `/api/docs/` (fechado em produção).
- Testes de domínio em Java puro, de API (Testcontainers + MockMvc) e de arquitetura (ArchUnit).
- `Dockerfile`, `railway.json`, CI (GitHub Actions) e Dependabot.

### Removido
- Código Node (Express, `node:sqlite`), `package.json` e a pasta de testes `node:test`.
- `POST /api/lojas/:codigo/sync`, `GET /api/lojas/:codigo` e o modelo "last write wins" com marcadores de remoção.

[Não lançado]: https://github.com/Faculdade-Senac-ADS-PI/JangadaHackathon-Back/compare/v2.0.0...HEAD
[2.0.0]: https://github.com/Faculdade-Senac-ADS-PI/JangadaHackathon-Back/releases/tag/v2.0.0
