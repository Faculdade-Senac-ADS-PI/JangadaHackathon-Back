-- Tabela de preços da loja: cada linha é um produto numa variante (ex.: Arroz 1 kg, Arroz 5 kg).
-- O dono fala ou escolhe os produtos e o app soma o valor do fiado ou da venda.
-- Preço em CENTAVOS. A remoção é física: um produto apagado não aparece em nenhum lançamento antigo
-- (o lançamento guarda só o valor e a descrição em texto).

CREATE TABLE produtos (
    id            uuid         PRIMARY KEY,
    loja_id       uuid         NOT NULL REFERENCES lojas (id) ON DELETE CASCADE,
    nome          varchar(60)  NOT NULL CHECK (length(btrim(nome)) > 0),
    -- tamanho, peso ou marca; vazio quando o produto só tem um preço
    variante      varchar(30)  NOT NULL DEFAULT '',
    preco         bigint       NOT NULL CHECK (preco > 0 AND preco <= 100000000),
    criado_em     timestamptz  NOT NULL DEFAULT now(),
    atualizado_em timestamptz  NOT NULL DEFAULT now()
);
-- o mesmo produto na mesma variante só aparece uma vez por loja (sem diferenciar maiúsculas)
CREATE UNIQUE INDEX ux_produtos_loja_nome_variante ON produtos (loja_id, lower(nome), lower(variante));
