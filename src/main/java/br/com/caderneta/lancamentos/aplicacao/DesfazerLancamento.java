package br.com.caderneta.lancamentos.aplicacao;

import java.util.UUID;

import br.com.caderneta.lancamentos.dominio.LancamentoExcecao;

/** Caso de uso: desfazer um lançamento (ele some do caderno e os saldos são recalculados). */
public class DesfazerLancamento {

    private final LancamentoRepositorio lancamentos;
    private final Transacao transacao;

    public DesfazerLancamento(LancamentoRepositorio lancamentos, Transacao transacao) {
        this.lancamentos = lancamentos;
        this.transacao = transacao;
    }

    public void executar(UUID lojaId, UUID lancamentoId) {
        transacao.escrita(() -> {
            if (!lancamentos.desfazer(lojaId, lancamentoId)) {
                throw LancamentoExcecao.naoEncontrado();
            }
            return null;
        });
    }
}
