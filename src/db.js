// Banco SQLite embutido no Node (node:sqlite) — sem dependência nativa para instalar.
import { DatabaseSync } from 'node:sqlite';
import { mkdirSync } from 'node:fs';
import { dirname } from 'node:path';
import { randomInt } from 'node:crypto';

const ALFABETO = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789'; // sem 0/O, 1/I/L para não confundir
export const FORMATO_CODIGO = /^[A-HJKMNP-Z2-9]{6}$/;

// tipo: 'fiado' (cliente levou sem pagar), 'pagamento' (cliente pagou fiado), 'avista' (venda paga na hora, sem cliente)
const tabelaLancamentos = (nome) => `CREATE TABLE IF NOT EXISTS ${nome} (
      loja TEXT NOT NULL REFERENCES lojas(codigo) ON DELETE CASCADE,
      id TEXT NOT NULL,
      cliente_id TEXT NOT NULL DEFAULT '',
      tipo TEXT NOT NULL CHECK (tipo IN ('fiado', 'pagamento', 'avista')),
      valor INTEGER NOT NULL CHECK (valor > 0),
      descricao TEXT NOT NULL DEFAULT '',
      data INTEGER NOT NULL,
      atualizado_em INTEGER NOT NULL,
      removido INTEGER NOT NULL DEFAULT 0,
      PRIMARY KEY (loja, id)
    );`;

/** Bancos criados antes da venda à vista têm o CHECK antigo: recria a tabela mantendo os dados. */
function migrarAvista(db) {
  const { sql } = db.prepare("SELECT sql FROM sqlite_master WHERE type = 'table' AND name = 'lancamentos'").get();
  if (sql.includes("'avista'")) return;
  db.exec('BEGIN');
  try {
    db.exec(`
      ${tabelaLancamentos('lancamentos_novo')}
      INSERT INTO lancamentos_novo SELECT * FROM lancamentos;
      DROP TABLE lancamentos;
      ALTER TABLE lancamentos_novo RENAME TO lancamentos;
      CREATE INDEX IF NOT EXISTS idx_lanc_cliente ON lancamentos (loja, cliente_id);
    `);
    db.exec('COMMIT');
  } catch (e) {
    db.exec('ROLLBACK');
    throw e;
  }
}

export function abrirBanco(caminho = ':memory:') {
  if (caminho !== ':memory:') mkdirSync(dirname(caminho), { recursive: true });
  const db = new DatabaseSync(caminho);
  db.exec(`
    PRAGMA journal_mode = WAL;
    PRAGMA foreign_keys = ON;
    CREATE TABLE IF NOT EXISTS lojas (
      codigo TEXT PRIMARY KEY,
      criado_em INTEGER NOT NULL,
      config TEXT NOT NULL DEFAULT '{}',
      config_atualizado_em INTEGER NOT NULL DEFAULT 0
    );
    CREATE TABLE IF NOT EXISTS clientes (
      loja TEXT NOT NULL REFERENCES lojas(codigo) ON DELETE CASCADE,
      id TEXT NOT NULL,
      nome TEXT NOT NULL,
      telefone TEXT NOT NULL DEFAULT '',
      criado_em INTEGER NOT NULL,
      atualizado_em INTEGER NOT NULL,
      removido INTEGER NOT NULL DEFAULT 0,
      PRIMARY KEY (loja, id)
    );
    ${tabelaLancamentos('lancamentos')}
    CREATE INDEX IF NOT EXISTS idx_lanc_cliente ON lancamentos (loja, cliente_id);
  `);
  migrarAvista(db);

  const st = {
    inserirLoja: db.prepare('INSERT INTO lojas (codigo, criado_em) VALUES (?, ?)'),
    buscarLoja: db.prepare('SELECT * FROM lojas WHERE codigo = ?'),
    clientes: db.prepare('SELECT * FROM clientes WHERE loja = ?'),
    lancamentos: db.prepare('SELECT * FROM lancamentos WHERE loja = ?'),
    // "last write wins": só sobrescreve se o registro que chegou é mais novo
    upsertCliente: db.prepare(`
      INSERT INTO clientes (loja, id, nome, telefone, criado_em, atualizado_em, removido)
      VALUES (?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT (loja, id) DO UPDATE SET
        nome = excluded.nome, telefone = excluded.telefone,
        atualizado_em = excluded.atualizado_em, removido = excluded.removido
      WHERE excluded.atualizado_em > clientes.atualizado_em`),
    upsertLancamento: db.prepare(`
      INSERT INTO lancamentos (loja, id, cliente_id, tipo, valor, descricao, data, atualizado_em, removido)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT (loja, id) DO UPDATE SET
        cliente_id = excluded.cliente_id, tipo = excluded.tipo, valor = excluded.valor,
        descricao = excluded.descricao, data = excluded.data,
        atualizado_em = excluded.atualizado_em, removido = excluded.removido
      WHERE excluded.atualizado_em > lancamentos.atualizado_em`),
    atualizarConfig: db.prepare(`
      UPDATE lojas SET config = ?, config_atualizado_em = ?
      WHERE codigo = ? AND config_atualizado_em < ?`),
  };

  function criarLoja() {
    for (let tentativa = 0; tentativa < 10; tentativa++) {
      const codigo = Array.from({ length: 6 }, () => ALFABETO[randomInt(ALFABETO.length)]).join('');
      try {
        st.inserirLoja.run(codigo, Date.now());
        return codigo;
      } catch (e) {
        if (!String(e.message).includes('UNIQUE')) throw e;
      }
    }
    throw new Error('Não foi possível gerar um código de loja');
  }

  function lerLoja(codigo) {
    const loja = st.buscarLoja.get(codigo);
    if (!loja) return null;
    return {
      codigo,
      config: { ...JSON.parse(loja.config), atualizadoEm: loja.config_atualizado_em },
      clientes: st.clientes.all(codigo).map((c) => ({
        id: c.id, nome: c.nome, telefone: c.telefone, criadoEm: c.criado_em,
        atualizadoEm: c.atualizado_em, removido: !!c.removido,
      })),
      lancamentos: st.lancamentos.all(codigo).map((l) => ({
        id: l.id, clienteId: l.cliente_id, tipo: l.tipo, valor: l.valor, descricao: l.descricao,
        data: l.data, atualizadoEm: l.atualizado_em, removido: !!l.removido,
      })),
    };
  }

  /** Mescla as alterações recebidas do celular e devolve o estado completo. */
  function sincronizar(codigo, { clientes = [], lancamentos = [], config }) {
    db.exec('BEGIN');
    try {
      for (const c of clientes) {
        st.upsertCliente.run(codigo, c.id, c.nome, c.telefone ?? '', c.criadoEm, c.atualizadoEm, c.removido ? 1 : 0);
      }
      for (const l of lancamentos) {
        st.upsertLancamento.run(codigo, l.id, l.clienteId ?? '', l.tipo, l.valor, l.descricao ?? '', l.data, l.atualizadoEm, l.removido ? 1 : 0);
      }
      if (config) {
        const { loja = '', pix = '' } = config;
        st.atualizarConfig.run(JSON.stringify({ loja, pix }), config.atualizadoEm, codigo, config.atualizadoEm);
      }
      db.exec('COMMIT');
    } catch (e) {
      db.exec('ROLLBACK');
      throw e;
    }
    return lerLoja(codigo);
  }

  return { criarLoja, lerLoja, sincronizar, fechar: () => db.close() };
}
