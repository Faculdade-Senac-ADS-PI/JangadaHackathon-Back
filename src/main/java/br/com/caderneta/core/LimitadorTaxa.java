package br.com.caderneta.core;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Limite de requisições por janela deslizante, igual ao throttling do DRF:
 * guarda o horário das últimas requisições de cada chave e bloqueia quando passa do máximo.
 *
 * Os contadores ficam em memória. Isso basta porque a API roda numa única instância
 * (um deploy com várias instâncias precisaria de um contador compartilhado).
 */
@Component
public class LimitadorTaxa {

    /** Resultado de uma tentativa: se passou e, quando não passou, quantos segundos esperar. */
    public record Resultado(boolean permitido, long esperarSegundos) {
    }

    /** Taxa já interpretada, ex.: "5/min" vira (5, 60000 ms). */
    public record Taxa(int maximo, long janelaMs) {

        public static Taxa de(String texto) {
            String[] partes = texto.trim().split("/");
            int maximo = Integer.parseInt(partes[0].trim());
            long segundos = switch (partes[1].trim().charAt(0)) {
                case 's' -> 1;
                case 'm' -> 60;
                case 'h' -> 3600;
                case 'd' -> 86400;
                default -> throw new IllegalArgumentException("Período inválido em: " + texto);
            };
            return new Taxa(maximo, segundos * 1000);
        }
    }

    private final Map<String, Deque<Long>> historico = new ConcurrentHashMap<>();

    public Resultado tentar(String chave, Taxa taxa) {
        Deque<Long> horarios = historico.computeIfAbsent(chave, k -> new ArrayDeque<>());
        synchronized (horarios) {
            long agora = System.currentTimeMillis();
            while (!horarios.isEmpty() && horarios.peekLast() <= agora - taxa.janelaMs()) {
                horarios.pollLast();
            }
            if (horarios.size() >= taxa.maximo()) {
                long espera = (horarios.peekLast() + taxa.janelaMs() - agora + 999) / 1000;
                return new Resultado(false, Math.max(1, espera));
            }
            horarios.addFirst(agora);
            return new Resultado(true, 0);
        }
    }

    /** Zera todos os contadores (usado nos testes). */
    public void limpar() {
        historico.clear();
    }
}
