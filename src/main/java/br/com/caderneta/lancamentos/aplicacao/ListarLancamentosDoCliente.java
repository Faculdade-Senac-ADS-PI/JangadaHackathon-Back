package br.com.caderneta.lancamentos.aplicacao;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import br.com.caderneta.lancamentos.dominio.Lancamento;
import br.com.caderneta.lancamentos.dominio.LancamentoExcecao;
import br.com.caderneta.lancamentos.dominio.SituacaoCliente;
import br.com.caderneta.lancamentos.dominio.Situacoes;
import br.com.caderneta.lancamentos.dominio.TipoLancamento;

/** Caso de uso: o extrato de um cliente (do mais recente para o mais antigo), com o saldo dele. */
public class ListarLancamentosDoCliente {

    /** @param falta para fiado: quanto ainda falta dele (null nos outros tipos) */
    public record Item(Lancamento lancamento, Long falta) {
    }

    public record Extrato(UUID clienteId, long saldo, Instant desde, List<Item> itens) {
    }

    private final LancamentoRepositorio lancamentos;
    private final ClienteConsulta clientes;
    private final Transacao transacao;

    public ListarLancamentosDoCliente(LancamentoRepositorio lancamentos, ClienteConsulta clientes,
            Transacao transacao) {
        this.lancamentos = lancamentos;
        this.clientes = clientes;
        this.transacao = transacao;
    }

    public Extrato executar(UUID lojaId, UUID clienteId) {
        return transacao.leitura(() -> {
            if (!clientes.existe(lojaId, clienteId)) {
                throw LancamentoExcecao.naoEncontrado();
            }
            List<Lancamento> todos = lancamentos.doCliente(lojaId, clienteId);
            SituacaoCliente situacao = Situacoes.calcular(todos);
            List<Item> itens = todos.stream()
                    .sorted(Comparator.comparing(Lancamento::data).thenComparing(Lancamento::criadoEm).reversed())
                    .map(l -> new Item(l, l.tipo() == TipoLancamento.FIADO ? situacao.faltaDe(l) : null))
                    .toList();
            return new Extrato(clienteId, situacao.saldo(), situacao.desde(), itens);
        });
    }
}
