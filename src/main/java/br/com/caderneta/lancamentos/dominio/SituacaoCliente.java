package br.com.caderneta.lancamentos.dominio;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Como está a conta de um cliente.
 *
 * @param saldo  fiado menos pagamentos, em centavos (negativo = o cliente pagou a mais)
 * @param desde  data do fiado mais antigo ainda em aberto (null se não deve nada)
 * @param prazos quanto tempo cada fiado quitado levou para ser pago
 * @param falta  para cada fiado, quanto ainda falta pagar dele (já descontados os pagamentos)
 * @param ultimo data do último movimento do cliente (null se nunca houve)
 */
public record SituacaoCliente(long saldo, Instant desde, List<Prazo> prazos, Map<UUID, Long> falta, Instant ultimo) {

    /** Um fiado que foi quitado: quando foi pago e quantos dias levou. */
    public record Prazo(Instant pagoEm, double dias) {
    }

    public static final SituacaoCliente VAZIA = new SituacaoCliente(0, null, List.of(), Map.of(), null);

    /** Quanto ainda falta de um fiado (o valor inteiro se nada o abateu). */
    public long faltaDe(Lancamento fiado) {
        return falta.getOrDefault(fiado.id(), fiado.valor());
    }
}
