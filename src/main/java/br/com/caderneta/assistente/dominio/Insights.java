package br.com.caderneta.assistente.dominio;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/**
 * O que o assistente diz à loja: quem cobrar hoje, o risco de cada cliente e o resumo do mês.
 * Tudo vem de regras fixas (nada de IA): cada item traz o "porquê" em uma frase curta.
 */
public record Insights(Instant geradoEm, List<AnaliseCliente> cobrarHoje, List<AnaliseCliente> clientes,
        ResumoDoMes resumoMes) {

    /** Cliente que o assistente conhece (só o necessário). */
    public record ClienteInfo(UUID id, String nome, String telefone) {
    }

    /**
     * Análise de um cliente.
     *
     * @param saldo         quanto deve (centavos)
     * @param diasEmAberto  há quantos dias deve (desde o fiado mais antigo em aberto); null se não deve
     * @param prioridade    0 a 100: quanto maior, mais cedo cobrar (valor x idade da dívida x histórico)
     * @param porque        a razão em uma frase curta
     * @param sugestao      o que fazer
     */
    public record AnaliseCliente(ClienteInfo cliente, long saldo, Long diasEmAberto, Risco risco, int prioridade,
            String porque, String sugestao) {
    }

    /** Um ponto de atenção do mês com a explicação. */
    public record Destaque(String titulo, String porque) {
    }

    public record ResumoDoMes(YearMonth mes, long vendido, long entrou, long aReceber, Double taxaRecuperacao,
            String frase, List<Destaque> destaques) {
    }
}
