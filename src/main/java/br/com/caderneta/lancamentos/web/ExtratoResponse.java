package br.com.caderneta.lancamentos.web;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import br.com.caderneta.lancamentos.aplicacao.ListarLancamentosDoCliente.Extrato;

/** Extrato de um cliente: saldo, desde quando deve e os lançamentos (mais recentes primeiro). */
public record ExtratoResponse(UUID clienteId, long saldo, Instant desde, List<LancamentoResponse> lancamentos) {

    static ExtratoResponse de(Extrato e) {
        return new ExtratoResponse(e.clienteId(), e.saldo(), e.desde(), e.itens().stream()
                .map(i -> LancamentoResponse.de(i.lancamento(), i.falta(), null))
                .toList());
    }
}
