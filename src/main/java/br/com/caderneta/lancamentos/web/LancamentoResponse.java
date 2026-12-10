package br.com.caderneta.lancamentos.web;

import java.time.Instant;
import java.util.UUID;

import br.com.caderneta.lancamentos.dominio.Lancamento;

/**
 * Um lançamento na resposta da API. Valores em centavos.
 *
 * @param falta        só no fiado: quanto ainda falta pagar dele
 * @param saldoCliente só ao criar: saldo do cliente depois do lançamento
 */
public record LancamentoResponse(UUID id, UUID clienteId, String tipo, long valor, String descricao, Instant data,
        Long falta, Long saldoCliente) {

    static LancamentoResponse de(Lancamento l, Long falta, Long saldoCliente) {
        return new LancamentoResponse(l.id(), l.clienteId(), l.tipo().codigo(), l.valor(), l.descricao(), l.data(),
                falta, saldoCliente);
    }
}
