// Validação manual do corpo do /sync (sem bibliotecas externas).

const LIMITE_CLIENTES = 5000;
const LIMITE_LANCAMENTOS = 50000;
const MAX_VALOR = 100_000_000; // R$ 1 milhão em centavos

const texto = (v, max) => typeof v === 'string' && v.length <= max;
const textoOpc = (v, max) => v === undefined || texto(v, max);
const id = (v) => typeof v === 'string' && /^[\w-]{1,40}$/.test(v);
const tempo = (v) => Number.isSafeInteger(v) && v > 0;
const bool = (v) => v === undefined || typeof v === 'boolean';

export function validarSync(corpo) {
  if (!corpo || typeof corpo !== 'object') return 'Corpo inválido';
  const { clientes = [], lancamentos = [], config } = corpo;
  if (!Array.isArray(clientes) || clientes.length > LIMITE_CLIENTES) return 'clientes inválido';
  if (!Array.isArray(lancamentos) || lancamentos.length > LIMITE_LANCAMENTOS) return 'lancamentos inválido';

  for (const [i, c] of clientes.entries()) {
    if (!c || !id(c.id) || !texto(c.nome, 60) || !c.nome.trim() || !textoOpc(c.telefone, 30)
      || !tempo(c.criadoEm) || !tempo(c.atualizadoEm) || !bool(c.removido)) {
      return `clientes[${i}] inválido`;
    }
  }
  for (const [i, l] of lancamentos.entries()) {
    // venda à vista não tem cliente (clienteId vazio); fiado e pagamento exigem cliente
    const clienteOk = l?.tipo === 'avista' ? (l.clienteId ?? '') === '' : id(l?.clienteId);
    if (!l || !id(l.id) || !clienteOk || !['fiado', 'pagamento', 'avista'].includes(l.tipo)
      || !Number.isSafeInteger(l.valor) || l.valor <= 0 || l.valor > MAX_VALOR
      || !textoOpc(l.descricao, 100) || !tempo(l.data) || !tempo(l.atualizadoEm) || !bool(l.removido)) {
      return `lancamentos[${i}] inválido`;
    }
  }
  if (config !== undefined) {
    if (!config || typeof config !== 'object' || !textoOpc(config.loja, 60) || !textoOpc(config.pix, 80)
      || !Number.isSafeInteger(config.atualizadoEm) || config.atualizadoEm < 0) {
      return 'config inválido';
    }
  }
  return null;
}
