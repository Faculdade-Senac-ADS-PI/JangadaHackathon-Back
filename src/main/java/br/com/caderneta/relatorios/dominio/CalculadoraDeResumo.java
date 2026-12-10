package br.com.caderneta.relatorios.dominio;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import br.com.caderneta.lancamentos.dominio.Lancamento;
import br.com.caderneta.lancamentos.dominio.SituacaoCliente;
import br.com.caderneta.lancamentos.dominio.Situacoes;
import br.com.caderneta.lancamentos.dominio.TipoLancamento;

/**
 * Calcula o resumo do mês (a "Agenda" do app). Java puro. Recebe só lançamentos que estão valendo
 * (sem os desfeitos e sem os de clientes apagados).
 */
public final class CalculadoraDeResumo {

    private static final Comparator<Lancamento> MAIS_RECENTE_PRIMEIRO = Comparator
            .comparing(Lancamento::data).thenComparing(Lancamento::criadoEm).reversed();

    private CalculadoraDeResumo() {
    }

    public static ResumoMes calcular(Collection<Lancamento> lancamentos, YearMonth mes, ZoneId fuso) {
        Instant ini = mes.atDay(1).atStartOfDay(fuso).toInstant();
        Instant fim = mes.plusMonths(1).atDay(1).atStartOfDay(fuso).toInstant();

        List<Lancamento> doMes = lancamentos.stream().filter(l -> dentro(l.data(), ini, fim)).toList();
        Totais totais = Totais.de(doMes);

        // % recuperado: recebido no mês ÷ (o que já estava em aberto antes do mês + fiado novo do mês)
        Totais antes = Totais.de(lancamentos.stream().filter(l -> l.data().isBefore(ini)).toList());
        long base = Math.max(0, antes.fiado() - antes.recebido()) + totais.fiado();

        // quanto ficou a receber no fim do mês: por cliente, nunca negativo (quem pagou a mais não "abate" os outros)
        Map<UUID, List<Lancamento>> porCliente = new HashMap<>();
        for (Lancamento l : lancamentos) {
            if (l.clienteId() != null && l.data().isBefore(fim)) {
                porCliente.computeIfAbsent(l.clienteId(), k -> new ArrayList<>()).add(l);
            }
        }
        long aReceber = porCliente.values().stream()
                .mapToLong(ls -> {
                    Totais t = Totais.de(ls);
                    return Math.max(0, t.fiado() - t.recebido());
                })
                .sum();

        // prazos dos fiados quitados no mês e quanto falta (hoje) de cada fiado, já com pagamentos parciais
        Map<UUID, SituacaoCliente> situacoes = Situacoes.porCliente(lancamentos);
        List<SituacaoCliente.Prazo> prazos = situacoes.values().stream()
                .flatMap(s -> s.prazos().stream())
                .filter(p -> dentro(p.pagoEm(), ini, fim))
                .toList();
        Map<UUID, Long> falta = new HashMap<>();
        situacoes.values().forEach(s -> falta.putAll(s.falta()));

        // agrupa o mês por dia (no fuso da loja), do mais recente para o mais antigo
        Map<LocalDate, List<Lancamento>> porDia = new TreeMap<>(Comparator.reverseOrder());
        for (Lancamento l : doMes) {
            porDia.computeIfAbsent(l.data().atZone(fuso).toLocalDate(), k -> new ArrayList<>()).add(l);
        }
        List<ResumoMes.Dia> dias = new ArrayList<>();
        porDia.forEach((dia, lancsDoDia) -> {
            List<ResumoMes.Linha> linhas = lancsDoDia.stream()
                    .sorted(MAIS_RECENTE_PRIMEIRO)
                    .map(l -> new ResumoMes.Linha(l,
                            l.tipo() == TipoLancamento.FIADO ? falta.getOrDefault(l.id(), l.valor()) : null))
                    .toList();
            long faltaFiado = linhas.stream().mapToLong(li -> li.falta() == null ? 0 : li.falta()).sum();
            dias.add(new ResumoMes.Dia(dia, Totais.de(lancsDoDia), faltaFiado, linhas));
        });

        Double taxa = base > 0 ? (double) totais.recebido() / base : null;
        Double diasMedios = prazos.isEmpty() ? null
                : prazos.stream().mapToDouble(SituacaoCliente.Prazo::dias).average().orElse(0);
        return new ResumoMes(mes, totais, aReceber, taxa, diasMedios, List.copyOf(dias));
    }

    private static boolean dentro(Instant t, Instant ini, Instant fim) {
        return !t.isBefore(ini) && t.isBefore(fim);
    }
}
