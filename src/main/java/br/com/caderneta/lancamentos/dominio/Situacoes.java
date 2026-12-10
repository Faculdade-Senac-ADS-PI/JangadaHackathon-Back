package br.com.caderneta.lancamentos.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A regra central do caderno: os pagamentos abatem os fiados MAIS ANTIGOS primeiro (FIFO).
 * É daqui que saem o saldo, "desde quando" o cliente deve e quanto falta de cada fiado.
 * Java puro: não conhece banco, HTTP nem framework.
 */
public final class Situacoes {

    private static final double MS_POR_DIA = 86_400_000.0;

    /** Ordem cronológica; no mesmo instante vale a ordem em que foram lançados. */
    private static final Comparator<Lancamento> CRONOLOGICA = Comparator
            .comparing(Lancamento::data)
            .thenComparing(Lancamento::criadoEm, Comparator.nullsFirst(Comparator.naturalOrder()));

    private Situacoes() {
    }

    /** Fiado em aberto durante o cálculo. */
    private static final class Aberto {
        final UUID id;
        final Instant data;
        long resta;

        Aberto(UUID id, Instant data, long resta) {
            this.id = id;
            this.data = data;
            this.resta = resta;
        }
    }

    /** Situação de UM cliente a partir dos lançamentos dele (vendas à vista são ignoradas). */
    public static SituacaoCliente calcular(Collection<Lancamento> doCliente) {
        List<Lancamento> ordenados = doCliente.stream()
                .filter(l -> l.tipo() != TipoLancamento.AVISTA)
                .sorted(CRONOLOGICA)
                .toList();
        if (ordenados.isEmpty()) {
            return SituacaoCliente.VAZIA;
        }

        Deque<Aberto> abertos = new ArrayDeque<>();
        List<SituacaoCliente.Prazo> prazos = new ArrayList<>();
        Map<UUID, Long> falta = new LinkedHashMap<>();
        long saldo = 0;

        for (Lancamento l : ordenados) {
            if (l.tipo() == TipoLancamento.FIADO) {
                saldo += l.valor();
                abertos.addLast(new Aberto(l.id(), l.data(), l.valor()));
                falta.put(l.id(), l.valor());
            } else {
                saldo -= l.valor();
                long pagamento = l.valor();
                while (pagamento > 0 && !abertos.isEmpty()) {
                    Aberto fiado = abertos.peekFirst();
                    long usa = Math.min(fiado.resta, pagamento);
                    fiado.resta -= usa;
                    falta.put(fiado.id, fiado.resta);
                    pagamento -= usa;
                    if (fiado.resta == 0) {
                        double dias = Duration.between(fiado.data, l.data()).toMillis() / MS_POR_DIA;
                        prazos.add(new SituacaoCliente.Prazo(l.data(), dias));
                        abertos.pollFirst();
                    }
                }
            }
        }
        Instant desde = abertos.isEmpty() ? null : abertos.peekFirst().data;
        return new SituacaoCliente(saldo, desde, prazos, falta, ordenados.getLast().data());
    }

    /** Situação de cada cliente que tem lançamentos (a chave é o id do cliente). Vendas à vista não entram. */
    public static Map<UUID, SituacaoCliente> porCliente(Collection<Lancamento> lancamentos) {
        Map<UUID, List<Lancamento>> agrupados = new HashMap<>();
        for (Lancamento l : lancamentos) {
            if (l.clienteId() != null) {
                agrupados.computeIfAbsent(l.clienteId(), k -> new ArrayList<>()).add(l);
            }
        }
        Map<UUID, SituacaoCliente> resultado = new HashMap<>();
        agrupados.forEach((cliente, lancs) -> resultado.put(cliente, calcular(lancs)));
        return resultado;
    }
}
