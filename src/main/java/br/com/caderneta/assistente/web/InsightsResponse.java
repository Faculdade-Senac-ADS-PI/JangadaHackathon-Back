package br.com.caderneta.assistente.web;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import br.com.caderneta.assistente.dominio.Insights;
import br.com.caderneta.assistente.dominio.Insights.AnaliseCliente;

/**
 * A resposta do assistente. Valores em centavos. Todo item traz "porque": a razão em uma frase curta.
 * risco: bom_pagador, atencao ou cobrar_ja (rotulo_risco é o texto para mostrar na tela).
 */
public record InsightsResponse(Instant geradoEm, List<AnaliseResponse> cobrarHoje, List<AnaliseResponse> clientes,
        ResumoResponse resumoMes) {

    /** @param diasEmAberto há quantos dias deve; null se não deve nada */
    public record AnaliseResponse(UUID clienteId, String nome, String telefone, long saldo, Long diasEmAberto,
            String risco, String rotuloRisco, int prioridade, String porque, String sugestao) {

        static AnaliseResponse de(AnaliseCliente a) {
            return new AnaliseResponse(a.cliente().id(), a.cliente().nome(), a.cliente().telefone(), a.saldo(),
                    a.diasEmAberto(), a.risco().codigo(), a.risco().rotulo(), a.prioridade(), a.porque(),
                    a.sugestao());
        }
    }

    public record DestaqueResponse(String titulo, String porque) {
    }

    public record ResumoResponse(int ano, int mes, long vendido, long entrou, long aReceber, Double taxaRecuperacao,
            String frase, List<DestaqueResponse> destaques) {
    }

    static InsightsResponse de(Insights i) {
        Insights.ResumoDoMes r = i.resumoMes();
        return new InsightsResponse(i.geradoEm(),
                i.cobrarHoje().stream().map(AnaliseResponse::de).toList(),
                i.clientes().stream().map(AnaliseResponse::de).toList(),
                new ResumoResponse(r.mes().getYear(), r.mes().getMonthValue(), r.vendido(), r.entrou(), r.aReceber(),
                        r.taxaRecuperacao(), r.frase(),
                        r.destaques().stream().map(d -> new DestaqueResponse(d.titulo(), d.porque())).toList()));
    }
}
