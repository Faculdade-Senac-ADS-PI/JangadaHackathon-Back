package br.com.caderneta.relatorios.dominio;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import br.com.caderneta.lancamentos.dominio.Lancamento;

/**
 * Resumo de um mês: totais, indicadores e a lista de dias com movimento (do mais recente para o mais antigo).
 *
 * @param aReceber        quanto ficou a receber de fiado no fim do mês (ou agora, se for o mês atual)
 * @param taxaRecuperacao recebido no mês ÷ (o que já estava em aberto + fiado novo do mês); null se a base é zero
 * @param diasMedios      média de dias que os fiados quitados no mês levaram para ser pagos; null se nenhum foi quitado
 */
public record ResumoMes(YearMonth mes, Totais totais, long aReceber, Double taxaRecuperacao, Double diasMedios,
        List<Dia> dias) {

    /** Um lançamento dentro do dia. falta só vale para fiado: quanto ainda falta pagar dele (hoje). */
    public record Linha(Lancamento lancamento, Long falta) {
    }

    /**
     * Um dia com movimento.
     *
     * @param faltaFiado quanto dos fiados deste dia ainda não foi pago
     */
    public record Dia(LocalDate dia, Totais totais, long faltaFiado, List<Linha> lancamentos) {
    }
}
