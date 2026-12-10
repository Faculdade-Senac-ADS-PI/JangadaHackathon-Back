-- Esquema inicial da Caderneta (caderno de fiado para o pequeno comércio).
-- O backend é a fonte única de verdade: não há tabelas de sincronização.
-- Valores em CENTAVOS (bigint). Remoção é lógica (removido) só para permitir "desfazer".

CREATE TABLE lojas (
    id            uuid         PRIMARY KEY,
    -- 6 caracteres sem 0, O, 1, I, L (para não confundir ao ditar ou digitar)
    codigo        varchar(6)   NOT NULL UNIQUE CHECK (codigo ~ '^[A-HJKMNP-Z2-9]{6}$'),
    pin_hash      varchar(100) NOT NULL,
    nome          varchar(60)  NOT NULL DEFAULT '',
    pix           varchar(80)  NOT NULL DEFAULT '',
    ativa         boolean      NOT NULL DEFAULT true,
    criado_em     timestamptz  NOT NULL DEFAULT now(),
    atualizado_em timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE clientes (
    id            uuid         PRIMARY KEY,
    loja_id       uuid         NOT NULL REFERENCES lojas (id) ON DELETE CASCADE,
    nome          varchar(60)  NOT NULL CHECK (length(btrim(nome)) > 0),
    telefone      varchar(30)  NOT NULL DEFAULT '',
    removido      boolean      NOT NULL DEFAULT false,
    criado_em     timestamptz  NOT NULL DEFAULT now(),
    atualizado_em timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_clientes_loja ON clientes (loja_id) WHERE NOT removido;

CREATE TABLE lancamentos (
    id          uuid         PRIMARY KEY,
    loja_id     uuid         NOT NULL REFERENCES lojas (id) ON DELETE CASCADE,
    -- venda à vista não tem cliente; fiado e pagamento exigem
    cliente_id  uuid         REFERENCES clientes (id) ON DELETE CASCADE,
    tipo        varchar(10)  NOT NULL CHECK (tipo IN ('fiado', 'pagamento', 'avista')),
    valor       bigint       NOT NULL CHECK (valor > 0 AND valor <= 100000000),
    descricao   varchar(100) NOT NULL DEFAULT '',
    data        timestamptz  NOT NULL,
    removido    boolean      NOT NULL DEFAULT false,
    criado_em   timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT ck_lancamento_cliente CHECK (
        (tipo = 'avista' AND cliente_id IS NULL) OR (tipo <> 'avista' AND cliente_id IS NOT NULL))
);
CREATE INDEX idx_lancamentos_loja_data ON lancamentos (loja_id, data) WHERE NOT removido;
CREATE INDEX idx_lancamentos_cliente ON lancamentos (loja_id, cliente_id) WHERE NOT removido;

-- Refresh tokens já usados (rotação): reutilizar um deles é recusado.
CREATE TABLE tokens_revogados (
    jti         varchar(64)  PRIMARY KEY,
    expira_em   timestamptz  NOT NULL,
    revogado_em timestamptz  NOT NULL DEFAULT now()
);
