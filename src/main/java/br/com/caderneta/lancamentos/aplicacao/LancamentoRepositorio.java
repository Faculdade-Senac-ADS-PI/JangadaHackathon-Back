package br.com.caderneta.lancamentos.aplicacao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import br.com.caderneta.lancamentos.dominio.Lancamento;

/**
 * Porta: como os casos de uso guardam e buscam lançamentos. Sempre dentro de uma loja
 * (lancamentos de outra loja não existem para quem pergunta) e só os que não foram desfeitos.
 */
public interface LancamentoRepositorio {

    void salvar(UUID lojaId, Lancamento lancamento);

    Optional<Lancamento> buscar(UUID lojaId, UUID id);

    /** Todos os lançamentos ativos de um cliente (qualquer ordem). */
    List<Lancamento> doCliente(UUID lojaId, UUID clienteId);

    /** Desfaz o lançamento (remoção lógica). Devolve false se ele não existe nessa loja. */
    boolean desfazer(UUID lojaId, UUID id);
}
