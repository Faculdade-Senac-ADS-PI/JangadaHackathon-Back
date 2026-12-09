# Arquitetura

## Visão geral

```
App (PWA, React)  ──HTTP/JSON──►  API Spring Boot  ──JDBC──►  PostgreSQL
   sempre online                    (fonte única de verdade)
```

Um único serviço. O app é **sempre online**: não existe sincronização, "última escrita vence" nem marcadores
de remoção para sincronizar. Remover é *lógico* (coluna `removido`) só para permitir **desfazer**.

## Pacotes (`br.com.caderneta`)

| Pacote | Estilo | O que tem |
|---|---|---|
| `core` | utilitários | erro padrão (`ErroApi`, `ErroHandler`), `SecurityConfig`, limite de requisições, validação de campos, Swagger, health |
| `lojas` | camadas simples | `Loja`, criar loja/login/refresh (`AuthService`, `JwtService`), `GET/PUT /loja` |
| `clientes` | camadas simples | `Cliente`, CRUD, lista com saldo e "desde" (pergunta aos lançamentos) |
| `lancamentos` | **Clean Architecture** | fiado, pagamento, à vista; a regra FIFO e o saldo; desfazer; o "caderno" lido por todos |
| `relatorios` | **Clean Architecture** | resumo do mês |
| `assistente` | **Clean Architecture** | quem cobrar hoje, risco por cliente, resumo em frases |
| `demo` | utilitário | `--popular-demo` e `--remover-demo` |

`lojas` e `clientes` seguem o estilo simples (Controller → Service → Repository): são só cadastro.
Os três módulos onde mora a regra de negócio são limpos.

## A loja é o "usuário"

Não há tabela de usuários. A **loja** entra com *código + PIN* e o JWT (`loja_id`) identifica a loja.
Toda rota de dados filtra pela loja do token: um cliente ou lançamento de outra loja **não existe** (404, nunca 403),
e tentar lançar em cliente alheio dá "Cliente não encontrado".

```
POST /auth/lojas  → código (6 caracteres sem 0,O,1,I,L) + PIN (BCrypt) → access (60 min) + refresh (7 dias)
POST /auth/login  → código + PIN
POST /auth/refresh→ gira o refresh (o antigo vai para a lista de revogados)
```

## Como uma requisição é tratada

1. **CORS e cabeçalhos de segurança** (Spring Security).
2. **Leitura do token**: o JWT vira a `Loja` logada. Inválido ou expirado → **401**.
3. **Limite de requisições** (`FiltroLimiteRequisicoes`): anônimo por IP, logado por loja, mais limites de login,
   cadastro de loja e renovação. Além disso o `AuthService` limita tentativas de PIN **por código** (um PIN de
   4 dígitos tem só 10 mil combinações).
4. **Controller → caso de uso / service**.
5. **Erros** viram sempre `{"erro": true, "status_code": N, "mensagem": "...", "detalhes": {...}}`.

## Clean Architecture

```
lancamentos/ (igual em relatorios/ e assistente/)
├── dominio/          # regras em Java puro (sem Spring, sem JPA)
├── aplicacao/        # casos de uso + portas (interfaces)
├── infraestrutura/   # adaptadores: JPA, SQL, transação, fiação (@Configuration)
└── web/              # controller e JSON de resposta
```

**Regra de dependência** (as setas apontam para quem é conhecido; nunca o contrário):

```
web ──────────────► aplicacao ──► dominio
infraestrutura ───► aplicacao ──► dominio
```

O `ArquiteturaTest` (ArchUnit) quebra o build se alguém violar isto. Ele também garante que:

- `dominio` e `aplicacao` não usam Spring, Jakarta nem Jackson;
- só `lancamentos` é a "base": `relatorios` e `assistente` podem usar o domínio e a aplicação dele, nunca a
  infraestrutura nem a web;
- `clientes`, `lojas` e `demo` falam com esses módulos só pelos casos de uso (camada `aplicacao`).

### Peças principais

| Peça | Onde | Papel |
|---|---|---|
| `Situacoes` | `lancamentos/dominio` | **FIFO**: pagamentos abatem os fiados mais antigos primeiro. Calcula `saldo`, `desde`, `falta` de cada fiado e os prazos de pagamento |
| `Lancamento` | `lancamentos/dominio` | valida valor (centavos, 1 a 100 000 000), tipo, cliente (obrigatório em fiado e pagamento, proibido na venda à vista) |
| `RegistrarLancamento`, `ListarLancamentosDoCliente`, `DesfazerLancamento`, `ConsultarSituacoes` | `lancamentos/aplicacao` | casos de uso |
| `LivroDaLoja` | `lancamentos/aplicacao` (porta) | "o caderno inteiro" da loja: clientes e lançamentos que estão valendo |
| `LivroDaLojaJdbc` | `lancamentos/infraestrutura` | implementa `LivroDaLoja` e `ClienteConsulta` com SQL |
| `CalculadoraDeResumo` | `relatorios/dominio` | resumo do mês (totais, a receber, taxa de recuperação, dias médios, dias com movimento) |
| `Assistente` | `assistente/dominio` | risco, prioridade, "quem cobrar hoje" e frases em português simples |
| `Transacao` / `TransacaoSpring` | aplicacao / infraestrutura | casos de uso rodam em transação sem conhecer o Spring |
| `LancamentosConfig`, `RelatoriosConfig`, `AssistenteConfig` | infraestrutura | criam os casos de uso e ligam as portas (a camada de aplicação não tem anotações) |

## Dinheiro e datas

- **Valores em centavos** (`long` / `bigint`), nunca decimal: sem erro de arredondamento.
- Datas como `Instant` (`timestamptz`), em ISO-8601 no JSON. O "dia" e o "mês" dos relatórios e do assistente
  usam o fuso `America/Sao_Paulo` (`FUSO`), porque 23h em São Paulo já é "amanhã" em UTC.
- Um lançamento fica no extrato pela `data` informada (padrão: agora); a ordem de empate usa `criado_em`.

## Banco de dados (Flyway, `V1__esquema.sql`)

| Tabela | Notas |
|---|---|
| `lojas` | `codigo` único (formato conferido por CHECK), `pin_hash` BCrypt, nome, pix |
| `clientes` | `loja_id` (FK, cascade), `removido` |
| `lancamentos` | `loja_id`, `cliente_id` (nulo só em `avista`, conferido por CHECK), `tipo`, `valor` (CHECK 1 a 100 000 000), `removido` |
| `tokens_revogados` | refresh tokens já usados (rotação) |

Índices por loja nos dados ativos. Apagar um cliente (`removido`) tira ele e a conta dele de todas as listas e
cálculos (a leitura do caderno ignora lançamentos de clientes apagados).

## Assistente (regras fixas, sem IA)

Ver o quadro de risco e prioridade no [README](../README.md#assistente-regras-fixas). Cada item devolve
`porque` em **uma frase curta** ("Deve R$ 40,00 há 35 dias, mais de um mês."), pensada para quem lê pouco.
As regras ficam em `Assistente.java`, com constantes nomeadas; mudar um limite é mudar uma constante e o teste.

## Testes

- **Domínio** (JUnit puro, sem Spring): `SituacoesTest` (FIFO, parcial, pagamento a mais), `LancamentoTest`,
  `CalculadoraDeResumoTest`, `AssistenteTest`.
- **API** (`TesteApi`: Spring completo + Postgres do Testcontainers + MockMvc; cada teste numa transação desfeita):
  criar loja, login, refresh, isolamento entre lojas, fluxo fiado → pagamento → saldo, validações, relatório,
  assistente, demo, CORS, cabeçalhos e Swagger.
- **Arquitetura** (ArchUnit): `ArquiteturaTest`.
