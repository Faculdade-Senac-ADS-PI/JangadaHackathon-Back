import { fileURLToPath } from 'node:url';
import { abrirBanco } from './db.js';
import { criarApp } from './app.js';

// --porta=NNNN (usado no dev) tem prioridade sobre PORT (usado por serviços de hospedagem)
const argPorta = process.argv.find((a) => a.startsWith('--porta='))?.split('=')[1];
const PORTA = Number(argPorta) || Number(process.env.PORT) || 3001;
const CAMINHO_BANCO = process.env.DB_PATH || fileURLToPath(new URL('../dados/caderneta.db', import.meta.url));
const PASTA_FRONTEND = fileURLToPath(new URL('../../frontend/dist', import.meta.url));

const banco = abrirBanco(CAMINHO_BANCO);
const app = criarApp({ banco, pastaFrontend: PASTA_FRONTEND, origensPermitidas: process.env.CORS_ORIGINS || '*' });

app.listen(PORTA, () => {
  console.log(`Caderneta API ouvindo em http://localhost:${PORTA}`);
});
