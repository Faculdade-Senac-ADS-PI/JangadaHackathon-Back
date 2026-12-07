import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { abrirBanco } from '../src/db.js';
import { criarApp } from '../src/app.js';

let servidor, base, banco;

before(async () => {
  banco = abrirBanco(':memory:');
  servidor = criarApp({ banco }).listen(0);
  await new Promise((r) => servidor.once('listening', r));
  base = `http://localhost:${servidor.address().port}/api`;
});
after(() => { servidor.close(); banco.fechar(); });

const post = (url, corpo) => fetch(base + url, {
  method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(corpo ?? {}),
});

const cliente = (o = {}) => ({ id: 'c1', nome: 'Maria', telefone: '', criadoEm: 1000, atualizadoEm: 1000, ...o });
const lanc = (o = {}) => ({ id: 'l1', clienteId: 'c1', tipo: 'fiado', valor: 1500, descricao: 'pão', data: 1000, atualizadoEm: 1000, ...o });

test('cria loja com código de 6 caracteres', async () => {
  const r = await post('/lojas');
  assert.equal(r.status, 201);
  const { codigo } = await r.json();
  assert.match(codigo, /^[A-Z2-9]{6}$/);
});

test('sincroniza e devolve estado mesclado (last write wins)', async () => {
  const { codigo } = await (await post('/lojas')).json();

  let r = await post(`/lojas/${codigo}/sync`, {
    clientes: [cliente()], lancamentos: [lanc()], config: { loja: 'Mercearia', pix: '123', atualizadoEm: 1000 },
  });
  assert.equal(r.status, 200);
  let d = await r.json();
  assert.equal(d.clientes.length, 1);
  assert.equal(d.lancamentos[0].valor, 1500);
  assert.equal(d.config.loja, 'Mercearia');

  // versão mais antiga não sobrescreve
  await post(`/lojas/${codigo}/sync`, { clientes: [cliente({ nome: 'Velho', atualizadoEm: 500 })] });
  // versão mais nova sobrescreve; remoção vira "tombstone"
  r = await post(`/lojas/${codigo}/sync`, { lancamentos: [lanc({ removido: true, atualizadoEm: 2000 })] });
  d = await r.json();
  assert.equal(d.clientes[0].nome, 'Maria');
  assert.equal(d.lancamentos[0].removido, true);

  // código aceito em minúsculas
  r = await fetch(`${base}/lojas/${codigo.toLowerCase()}`);
  assert.equal(r.status, 200);
});

test('lojas não enxergam dados umas das outras', async () => {
  const a = (await (await post('/lojas')).json()).codigo;
  const b = (await (await post('/lojas')).json()).codigo;
  await post(`/lojas/${a}/sync`, { clientes: [cliente({ id: 'so-da-a' })] });
  const d = await (await fetch(`${base}/lojas/${b}`)).json();
  assert.equal(d.clientes.length, 0);
});

test('aceita venda à vista sem cliente e recusa à vista com cliente', async () => {
  const { codigo } = await (await post('/lojas')).json();
  const avista = lanc({ id: 'v1', tipo: 'avista', clienteId: '', descricao: 'pão' });
  let r = await post(`/lojas/${codigo}/sync`, { lancamentos: [avista] });
  assert.equal(r.status, 200);
  assert.equal((await r.json()).lancamentos[0].tipo, 'avista');
  r = await post(`/lojas/${codigo}/sync`, { lancamentos: [{ ...avista, id: 'v2', clienteId: 'c1' }] });
  assert.equal(r.status, 400);
  r = await post(`/lojas/${codigo}/sync`, { lancamentos: [lanc({ id: 'f2', clienteId: '' })] });
  assert.equal(r.status, 400);
});

test('migra banco antigo (sem à vista) mantendo os dados', async () => {
  const { DatabaseSync } = await import('node:sqlite');
  const { mkdtempSync, rmSync } = await import('node:fs');
  const { join } = await import('node:path');
  const { tmpdir } = await import('node:os');
  const pasta = mkdtempSync(join(tmpdir(), 'caderneta-'));
  const arq = join(pasta, 'antigo.db');
  const velho = new DatabaseSync(arq);
  velho.exec(`
    CREATE TABLE lojas (codigo TEXT PRIMARY KEY, criado_em INTEGER NOT NULL, config TEXT NOT NULL DEFAULT '{}', config_atualizado_em INTEGER NOT NULL DEFAULT 0);
    CREATE TABLE lancamentos (loja TEXT NOT NULL REFERENCES lojas(codigo) ON DELETE CASCADE, id TEXT NOT NULL, cliente_id TEXT NOT NULL,
      tipo TEXT NOT NULL CHECK (tipo IN ('fiado', 'pagamento')), valor INTEGER NOT NULL CHECK (valor > 0), descricao TEXT NOT NULL DEFAULT '',
      data INTEGER NOT NULL, atualizado_em INTEGER NOT NULL, removido INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (loja, id));
    INSERT INTO lojas (codigo, criado_em) VALUES ('ABCDEF', 1);
    INSERT INTO lancamentos VALUES ('ABCDEF', 'l1', 'c1', 'fiado', 500, '', 1, 1, 0);
  `);
  velho.close();
  const b = abrirBanco(arq);
  const d = b.sincronizar('ABCDEF', { lancamentos: [lanc({ id: 'v1', tipo: 'avista', clienteId: '' })] });
  assert.deepEqual(d.lancamentos.map((l) => l.tipo).sort(), ['avista', 'fiado']);
  b.fechar();
  rmSync(pasta, { recursive: true, force: true });
});

test('responde CORS para o frontend em outro domínio', async () => {
  const r = await fetch(`${base}/lojas`, { method: 'OPTIONS', headers: { Origin: 'https://front.exemplo' } });
  assert.equal(r.status, 204);
  assert.equal(r.headers.get('access-control-allow-origin'), '*');
});

test('rejeita dados inválidos e lojas inexistentes', async () => {
  const { codigo } = await (await post('/lojas')).json();
  assert.equal((await post(`/lojas/${codigo}/sync`, { lancamentos: [lanc({ valor: -5 })] })).status, 400);
  assert.equal((await post(`/lojas/${codigo}/sync`, { lancamentos: [lanc({ tipo: 'roubo' })] })).status, 400);
  assert.equal((await post(`/lojas/${codigo}/sync`, { clientes: [cliente({ nome: '   ' })] })).status, 400);
  assert.equal((await fetch(`${base}/lojas/AAAAAA`)).status, 404);
  assert.equal((await fetch(`${base}/lojas/x`)).status, 400);
  const r = await fetch(`${base}/lojas/${codigo}/sync`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{quebrado' });
  assert.equal(r.status, 400);
});
