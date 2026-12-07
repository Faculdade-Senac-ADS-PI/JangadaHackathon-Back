# Caderneta — Backend

API da **Caderneta**, o caderno de fiado no celular.
Desafio Jangada Senac 2026.2 · Rota Tecnologia · T1 Digitalização do pequeno negócio.

Frontend: [frontend-desafio-jangada-hackathon](https://github.com/Faculdade-Senac-ADS-PI/frontend-desafio-jangada-hackathon)

## Tecnologias

- Node.js 22.13+ (usa o SQLite embutido `node:sqlite`, sem dependência nativa)
- Express 5
- Testes com `node:test`

## Rodando

```powershell
npm install
```

```powershell
npm run dev
```

A API sobe em http://localhost:3001.

```powershell
npm test
```

## Variáveis de ambiente

| Variável | Padrão | Para quê |
|---|---|---|
| `PORT` | `3001` | Porta HTTP |
| `DB_PATH` | `dados/caderneta.db` | Arquivo do banco SQLite. Em hospedagem (ex.: Railway), aponte para um volume persistente, como `/data/caderneta.db`, senão o banco é apagado a cada deploy |
| `CORS_ORIGINS` | `*` | Domínios do frontend autorizados, separados por vírgula |

## Rotas

| Método | Rota | O que faz |
|---|---|---|
| `POST` | `/api/lojas` | cria uma loja e devolve `{ codigo }` (6 caracteres, sem cadastro) |
| `GET` | `/api/lojas/:codigo` | estado completo da loja |
| `POST` | `/api/lojas/:codigo/sync` | recebe `{ clientes, lancamentos, config }`, mescla e devolve o estado completo |
| `GET` | `/api/saude` | health check |

## Tipos de lançamento

| Tipo | O que é | Cliente |
|---|---|---|
| `fiado` | cliente levou sem pagar | obrigatório |
| `pagamento` | cliente pagou o fiado | obrigatório |
| `avista` | venda paga na hora | vazio (`clienteId: ""`) |

Bancos criados antes do tipo `avista` são migrados automaticamente na inicialização, sem perder dados.

## Como a sincronização funciona

O app é *offline-first*: o celular salva tudo localmente e envia ao backend o que mudou.
Cada registro tem `atualizadoEm`; no `INSERT ... ON CONFLICT` o servidor só sobrescreve se a versão recebida for **mais nova** (*last write wins*).
Exclusões viram `removido: true` (*tombstone*), para que apagar e desfazer também sincronizem entre aparelhos.

## Estrutura

```
src/
  server.js      inicializa banco e servidor
  app.js         rotas Express + CORS
  db.js          schema SQLite e consultas
  validacao.js   validação do corpo do /sync
test/
  api.test.js    testes de integração da API
```

## Limitações conhecidas

- O código da loja é a única chave de acesso. Próximos passos: PIN opcional e limite de requisições.
