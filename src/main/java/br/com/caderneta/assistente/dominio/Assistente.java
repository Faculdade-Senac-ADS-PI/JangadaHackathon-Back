package br.com.caderneta.assistente.dominio;

import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import br.com.caderneta.assistente.dominio.Insights.AnaliseCliente;
import br.com.caderneta.assistente.dominio.Insights.ClienteInfo;
import br.com.caderneta.assistente.dominio.Insights.Destaque;
import br.com.caderneta.assistente.dominio.Insights.ResumoDoMes;
import br.com.caderneta.lancamentos.dominio.Lancamento;
import br.com.caderneta.lancamentos.dominio.SituacaoCliente;
import br.com.caderneta.lancamentos.dominio.Situacoes;
import br.com.caderneta.lancamentos.dominio.TipoLancamento;
import br.com.caderneta.relatorios.dominio.CalculadoraDeResumo;
import br.com.caderneta.relatorios.dominio.ResumoMes;
import br.com.caderneta.relatorios.dominio.Totais;

/**
 * O assistente financeiro da loja, feito só de regras simples e explicáveis (Java puro, sem IA).
 *
 * <h3>Risco do cliente</h3>
 * <ul>
 *   <li><b>Cobrar já</b>: deve há 30 dias ou mais; ou deve há 15 dias ou mais e costuma demorar 20 dias ou mais para pagar.</li>
 *   <li><b>Atenção</b>: deve há 15 dias ou mais; ou deve há 7 dias ou mais e (já costuma demorar, ou deve R$ 200 ou mais
 *       sem nunca ter pago nada).</li>
 *   <li><b>Bom pagador</b>: o resto (inclusive quem não deve nada).</li>
 * </ul>
 *
 * <h3>Prioridade (0 a 100)</h3>
 * Até 40 pontos pelo valor (R$ 200 ou mais = 40), até 40 pela idade da dívida (45 dias ou mais = 40) e até 20
 * pelo histórico (nunca pagou nada = 10; costuma demorar 20 dias ou mais = 20; 10 a 19 dias = 8).
 */
public final class Assistente {

    static final int DIAS_COBRAR_JA = 30;
    static final int DIAS_ATENCAO = 15;
    static final int DIAS_ATENCAO_COM_HISTORICO = 7;
    static final double DIAS_PAGADOR_LENTO = 20;
    static final long VALOR_ALTO = 20_000;     // R$ 200,00
    static final int MAX_COBRAR_HOJE = 5;

    private Assistente() {
    }

    public static Insights analisar(Collection<ClienteInfo> clientes, Collection<Lancamento> lancamentos,
            Instant agora, ZoneId fuso) {
        Map<UUID, List<Lancamento>> porCliente = new HashMap<>();
        for (Lancamento l : lancamentos) {
            if (l.clienteId() != null) {
                porCliente.computeIfAbsent(l.clienteId(), k -> new ArrayList<>()).add(l);
            }
        }

        List<AnaliseCliente> analises = clientes.stream()
                .map(c -> analisarCliente(c, porCliente.getOrDefault(c.id(), List.of()), agora))
                .sorted(Comparator
                        .comparing((AnaliseCliente a) -> a.risco()).reversed()
                        .thenComparing(Comparator.comparingInt(AnaliseCliente::prioridade).reversed())
                        .thenComparing(Comparator.comparingLong(AnaliseCliente::saldo).reversed())
                        .thenComparing(a -> a.cliente().nome(), String.CASE_INSENSITIVE_ORDER))
                .toList();

        List<AnaliseCliente> cobrarHoje = analises.stream()
                .filter(a -> a.risco() != Risco.BOM_PAGADOR && a.saldo() > 0)
                .sorted(Comparator.comparingInt(AnaliseCliente::prioridade).reversed()
                        .thenComparing(Comparator.comparingLong(AnaliseCliente::saldo).reversed()))
                .limit(MAX_COBRAR_HOJE)
                .toList();

        YearMonth mes = YearMonth.from(agora.atZone(fuso));
        return new Insights(agora, cobrarHoje, analises, resumoDoMes(lancamentos, mes, fuso));
    }

    static AnaliseCliente analisarCliente(ClienteInfo cliente, List<Lancamento> lancs, Instant agora) {
        SituacaoCliente situacao = Situacoes.calcular(lancs);
        long saldo = situacao.saldo();
        if (saldo <= 0) {
            return new AnaliseCliente(cliente, Math.max(0, saldo), null, Risco.BOM_PAGADOR, 0,
                    "Não deve nada.", "Nada a fazer.");
        }

        long idade = Math.max(0, Duration.between(situacao.desde(), agora).toDays());
        boolean jaPagouAlgo = lancs.stream().anyMatch(l -> l.tipo() == TipoLancamento.PAGAMENTO);
        Double media = situacao.prazos().isEmpty() ? null
                : situacao.prazos().stream().mapToDouble(SituacaoCliente.Prazo::dias).average().orElse(0);
        boolean lento = media != null && media >= DIAS_PAGADOR_LENTO;
        String deve = "Deve " + Texto.dinheiro(saldo) + " há " + Texto.dias(idade);

        Risco risco;
        String porque;
        if (idade >= DIAS_COBRAR_JA) {
            risco = Risco.COBRAR_JA;
            porque = deve + ", mais de um mês.";
        } else if (idade >= DIAS_ATENCAO && lento) {
            risco = Risco.COBRAR_JA;
            porque = "Costuma demorar " + Texto.dias(Math.round(media)) + " para pagar e já faz " + Texto.dias(idade) + ".";
        } else if (idade >= DIAS_ATENCAO) {
            risco = Risco.ATENCAO;
            porque = deve + ", já está passando da hora.";
        } else if (idade >= DIAS_ATENCAO_COM_HISTORICO && lento) {
            risco = Risco.ATENCAO;
            porque = "Costuma demorar " + Texto.dias(Math.round(media)) + " para pagar.";
        } else if (idade >= DIAS_ATENCAO_COM_HISTORICO && saldo >= VALOR_ALTO && !jaPagouAlgo) {
            risco = Risco.ATENCAO;
            porque = "Deve " + Texto.dinheiro(saldo) + " e ainda não pagou nada.";
        } else {
            risco = Risco.BOM_PAGADOR;
            porque = media != null
                    ? "Costuma pagar em " + Texto.dias(Math.round(media)) + "."
                    : idade == 0 ? "Fiado de hoje." : "Fiado novo, de " + Texto.dias(idade) + ".";
        }

        int pontosValor = (int) Math.min(40, saldo * 40 / VALOR_ALTO);
        int pontosIdade = (int) Math.min(40, idade * 40 / 45);
        int pontosHistorico = !jaPagouAlgo ? 10 : lento ? 20 : media != null && media >= 10 ? 8 : 0;
        int prioridade = Math.min(100, pontosValor + pontosIdade + pontosHistorico);

        return new AnaliseCliente(cliente, saldo, idade, risco, prioridade, porque, sugestao(risco, cliente));
    }

    private static String sugestao(Risco risco, ClienteInfo cliente) {
        boolean temTelefone = cliente.telefone() != null && !cliente.telefone().isBlank();
        return switch (risco) {
            case COBRAR_JA -> temTelefone ? "Chame no WhatsApp hoje." : "Fale com a pessoa hoje.";
            case ATENCAO -> "Lembre com jeito na próxima vez que ela vier.";
            case BOM_PAGADOR -> "Nada a fazer por enquanto.";
        };
    }

    static ResumoDoMes resumoDoMes(Collection<Lancamento> lancamentos, YearMonth mes, ZoneId fuso) {
        ResumoMes resumo = CalculadoraDeResumo.calcular(lancamentos, mes, fuso);
        Totais t = resumo.totais();
        List<Destaque> destaques = new ArrayList<>();

        if (t.vendido() == 0) {
            return new ResumoDoMes(mes, 0, t.entrou(), resumo.aReceber(), resumo.taxaRecuperacao(),
                    "Neste mês você ainda não anotou nenhuma venda.", destaques);
        }

        String frase = "Neste mês você vendeu " + Texto.dinheiro(t.vendido()) + ": "
                + Texto.dinheiro(t.avista()) + " à vista e " + Texto.dinheiro(t.fiado()) + " no fiado.";

        destaques.add(new Destaque("Entrou no caixa: " + Texto.dinheiro(t.entrou()),
                "É o que vendeu à vista mais o fiado que os clientes pagaram."));
        if (resumo.aReceber() > 0) {
            destaques.add(new Destaque("Falta receber: " + Texto.dinheiro(resumo.aReceber()),
                    "É o fiado que os clientes ainda não pagaram."));
        }
        if (resumo.taxaRecuperacao() != null) {
            long percentual = Math.round(resumo.taxaRecuperacao() * 100);
            destaques.add(new Destaque("Você recebeu " + percentual + "% do fiado",
                    "Conta o fiado antigo que estava em aberto e o fiado novo deste mês."));
        }
        if (t.fiado() * 2 > t.vendido()) {
            destaques.add(new Destaque("Mais da metade das vendas foi no fiado",
                    "Muito fiado deixa o caixa apertado; vender mais à vista ajuda."));
        }
        if (resumo.diasMedios() != null) {
            destaques.add(new Destaque("Os clientes levam " + Texto.dias(Math.round(resumo.diasMedios())) + " para pagar",
                    "É a média dos fiados que foram pagos por inteiro neste mês."));
        }
        return new ResumoDoMes(mes, t.vendido(), t.entrou(), resumo.aReceber(), resumo.taxaRecuperacao(), frase, destaques);
    }
}
