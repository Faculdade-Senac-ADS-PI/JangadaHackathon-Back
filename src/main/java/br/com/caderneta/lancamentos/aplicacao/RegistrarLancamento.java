package br.com.caderneta.lancamentos.aplicacao;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import br.com.caderneta.lancamentos.dominio.Lancamento;
import br.com.caderneta.lancamentos.dominio.LancamentoExcecao;
import br.com.caderneta.lancamentos.dominio.Situacoes;
import br.com.caderneta.lancamentos.dominio.SituacaoCliente;
import br.com.caderneta.lancamentos.dominio.TipoLancamento;

/** Caso de uso: anotar um fiado, um pagamento ou uma venda à vista. */
public class RegistrarLancamento {

    /** Dados como chegaram (tipo em texto, valor em centavos). A conferência das regras é do domínio. */
    public record Comando(UUID lojaId, UUID clienteId, String tipo, Long valor, String descricao, Instant data) {
    }

    /**
     * @param falta        para fiado: quanto ainda falta dele (null nos outros tipos)
     * @param saldoCliente saldo do cliente depois deste lançamento (null na venda à vista)
     */
    public record Resultado(Lancamento lancamento, Long falta, Long saldoCliente) {
    }

    private final LancamentoRepositorio lancamentos;
    private final ClienteConsulta clientes;
    private final Transacao transacao;
    private final Clock relogio;

    public RegistrarLancamento(LancamentoRepositorio lancamentos, ClienteConsulta clientes, Transacao transacao,
            Clock relogio) {
        this.lancamentos = lancamentos;
        this.clientes = clientes;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    public Resultado executar(Comando comando) {
        return transacao.escrita(() -> {
            Lancamento novo = Lancamento.novo(comando.clienteId(), comando.tipo(), comando.valor(),
                    comando.descricao(), comando.data(), relogio.instant());

            if (novo.clienteId() != null && !clientes.existe(comando.lojaId(), novo.clienteId())) {
                throw LancamentoExcecao.invalido("cliente_id", "Cliente não encontrado.");
            }
            lancamentos.salvar(comando.lojaId(), novo);

            if (novo.clienteId() == null) {
                return new Resultado(novo, null, null);
            }
            SituacaoCliente situacao = Situacoes.calcular(lancamentos.doCliente(comando.lojaId(), novo.clienteId()));
            Long falta = novo.tipo() == TipoLancamento.FIADO ? situacao.faltaDe(novo) : null;
            return new Resultado(novo, falta, situacao.saldo());
        });
    }
}
