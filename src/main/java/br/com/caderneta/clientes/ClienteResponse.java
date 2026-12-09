package br.com.caderneta.clientes;

import java.time.Instant;
import java.util.UUID;

import br.com.caderneta.lancamentos.aplicacao.ConsultarSituacoes.Resumo;

/**
 * Cliente com a situação da conta.
 *
 * @param saldo             quanto deve, em centavos (negativo = pagou a mais)
 * @param desde             data do fiado mais antigo ainda em aberto (null se não deve nada)
 * @param ultimoMovimento   data do último fiado ou pagamento (null se nunca houve)
 */
public record ClienteResponse(UUID id, String nome, String telefone, long saldo, Instant desde,
        Instant ultimoMovimento, Instant criadoEm) {

    static ClienteResponse de(Cliente c, Resumo r) {
        return new ClienteResponse(c.getId(), c.getNome(), c.getTelefone(), r.saldo(), r.desde(),
                r.ultimoMovimento(), c.getCriadoEm());
    }
}
