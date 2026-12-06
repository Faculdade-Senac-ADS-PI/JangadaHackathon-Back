import express from 'express';
import { existsSync } from 'node:fs';
import { join } from 'node:path';
import { FORMATO_CODIGO } from './db.js';
import { validarSync } from './validacao.js';

/**
 * API da Caderneta.
 *   POST /api/lojas                 -> cria uma loja e devolve { codigo }
 *   GET  /api/lojas/:codigo         -> estado completo da loja
 *   POST /api/lojas/:codigo/sync    -> envia alterações e recebe o estado mesclado
 */
export function criarApp({ banco, pastaFrontend, origensPermitidas = '*' } = {}) {
  const app = express();
  app.disable('x-powered-by');

  // CORS: permite o frontend hospedado em outro domínio (ex.: Vercel/Netlify) chamar a API.
  const origens = origensPermitidas === '*' ? '*' : origensPermitidas.split(',').map((o) => o.trim());
  app.use('/api', (req, res, next) => {
    const origem = req.headers.origin;
    if (origens === '*') res.set('Access-Control-Allow-Origin', '*');
    else if (origem && origens.includes(origem)) res.set({ 'Access-Control-Allow-Origin': origem, Vary: 'Origin' });
    res.set({ 'Access-Control-Allow-Methods': 'GET,POST,OPTIONS', 'Access-Control-Allow-Headers': 'Content-Type' });
    if (req.method === 'OPTIONS') return res.sendStatus(204);
    next();
  });

  app.use(express.json({ limit: '5mb' }));

  app.get('/api/saude', (_req, res) => res.json({ ok: true }));

  app.post('/api/lojas', (_req, res) => {
    res.status(201).json({ codigo: banco.criarLoja() });
  });

  app.param('codigo', (req, res, next, codigo) => {
    const c = String(codigo).toUpperCase();
    if (!FORMATO_CODIGO.test(c)) return res.status(400).json({ erro: 'Código inválido' });
    req.codigo = c;
    next();
  });

  app.get('/api/lojas/:codigo', (req, res) => {
    const loja = banco.lerLoja(req.codigo);
    if (!loja) return res.status(404).json({ erro: 'Loja não encontrada' });
    res.json(loja);
  });

  app.post('/api/lojas/:codigo/sync', (req, res) => {
    if (!banco.lerLoja(req.codigo)) return res.status(404).json({ erro: 'Loja não encontrada' });
    const erro = validarSync(req.body);
    if (erro) return res.status(400).json({ erro });
    res.json(banco.sincronizar(req.codigo, req.body));
  });

  app.use('/api', (_req, res) => res.status(404).json({ erro: 'Rota não encontrada' }));

  // Em produção o backend também entrega o frontend já compilado (um deploy só).
  if (pastaFrontend && existsSync(pastaFrontend)) {
    app.use(express.static(pastaFrontend));
    app.get('/{*caminho}', (_req, res) => res.sendFile(join(pastaFrontend, 'index.html')));
  }

  app.use((err, _req, res, _next) => {
    if (err.type === 'entity.parse.failed') return res.status(400).json({ erro: 'JSON inválido' });
    if (err.type === 'entity.too.large') return res.status(413).json({ erro: 'Dados grandes demais' });
    console.error(err);
    res.status(500).json({ erro: 'Erro interno' });
  });

  return app;
}
