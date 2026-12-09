package br.com.caderneta.relatorios.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.caderneta.lancamentos.dominio.Lancamento;
import br.com.caderneta.lancamentos.dominio.TipoLancamento;

/** Porta dos casos de resumoMes do app (lib.test.js), em Java puro. */
class CalculadoraDeResumoTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final UUID CLIENTE = UUID.randomUUID();
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);

    private static Instant t(int mes, int dia, int hora) {
        return LocalDateTime.of(2026, mes, dia, hora, 0).atZone(FUSO).toInstant();
    }

    private static Lancamento l(TipoLancamento tipo, long valor, Instant data) {
        return new Lancamento(UUID.randomUUID(), tipo == TipoLancamento.AVISTA ? null : CLIENTE, tipo, valor, "", data, data);
    }

    @Test
    void somaAVistaFiadoERecebidoDoMesEAgrupaPorDia() {
        Lancamento nov = l(TipoLancamento.FIADO, 4000, t(11, 20, 10)); // em aberto antes do mês
        Lancamento a1 = l(TipoLancamento.AVISTA, 1000, t(12, 3, 10));
        Lancamento a2 = l(TipoLancamento.AVISTA, 500, t(12, 3, 15));
        Lancamento f1 = l(TipoLancamento.FIADO, 2000, t(12, 3, 11));
        Lancamento p1 = l(TipoLancamento.PAGAMENTO, 3000, t(12, 5, 10));

        ResumoMes r = CalculadoraDeResumo.calcular(List.of(nov, a1, a2, f1, p1), DEZEMBRO, FUSO);

        assertThat(r.totais().avista()).isEqualTo(1500);
        assertThat(r.totais().fiado()).isEqualTo(2000);
        assertThat(r.totais().recebido()).isEqualTo(3000);
        assertThat(r.totais().vendido()).isEqualTo(3500);
        assertThat(r.totais().entrou()).isEqualTo(4500);
        assertThat(r.aReceber()).isEqualTo(3000);                 // 4000 + 2000 - 3000
        assertThat(r.taxaRecuperacao()).isEqualTo(3000.0 / 6000); // recebido ÷ (aberto antes + fiado do mês)
        assertThat(r.dias()).extracting(ResumoMes.Dia::dia).containsExactly(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 3));
        assertThat(r.dias().get(1).totais().vendido()).isEqualTo(3500);
        assertThat(r.dias().get(1).lancamentos()).hasSize(3);
        // dentro do dia, o mais recente primeiro
        assertThat(r.dias().get(1).lancamentos().getFirst().lancamento()).isEqualTo(a2);

        assertThat(CalculadoraDeResumo.calcular(List.of(nov, a1, a2, f1, p1), YearMonth.of(2026, 11), FUSO)
                .totais().fiado()).isEqualTo(4000);
    }

    @Test
    void pagamentoParcialApareceComoFaltaNoDiaEEmCadaFiado() {
        Lancamento f1 = l(TipoLancamento.FIADO, 10000, t(12, 7, 9));
        Lancamento f2 = l(TipoLancamento.FIADO, 300, t(12, 7, 10));
        Lancamento p1 = l(TipoLancamento.PAGAMENTO, 5000, t(12, 7, 11));

        ResumoMes r = CalculadoraDeResumo.calcular(List.of(f1, f2, p1), DEZEMBRO, FUSO);

        ResumoMes.Dia dia = r.dias().getFirst();
        assertThat(dia.totais().fiado()).isEqualTo(10300);
        assertThat(dia.faltaFiado()).isEqualTo(5300);
        assertThat(dia.lancamentos().stream().filter(li -> li.lancamento().equals(f1)).findFirst().orElseThrow().falta())
                .isEqualTo(5000);
        // pagamentos e vendas à vista não têm "falta"
        assertThat(dia.lancamentos().stream().filter(li -> li.lancamento().equals(p1)).findFirst().orElseThrow().falta())
                .isNull();
    }

    @Test
    void diasMediosContaSoFiadosQuitadosNoMes() {
        Lancamento f1 = l(TipoLancamento.FIADO, 1000, t(12, 1, 10));
        Lancamento p1 = l(TipoLancamento.PAGAMENTO, 1000, t(12, 11, 10)); // 10 dias
        Lancamento f2 = l(TipoLancamento.FIADO, 500, t(12, 2, 10));       // continua em aberto

        ResumoMes r = CalculadoraDeResumo.calcular(List.of(f1, p1, f2), DEZEMBRO, FUSO);

        assertThat(r.diasMedios()).isEqualTo(10.0);
        assertThat(CalculadoraDeResumo.calcular(List.of(f1, p1, f2), YearMonth.of(2026, 11), FUSO).diasMedios()).isNull();
    }

    @Test
    void mesSemMovimentoTemIndicadoresNulosETudoZerado() {
        ResumoMes r = CalculadoraDeResumo.calcular(List.of(), DEZEMBRO, FUSO);

        assertThat(r.totais()).isEqualTo(Totais.ZERO);
        assertThat(r.aReceber()).isZero();
        assertThat(r.taxaRecuperacao()).isNull();
        assertThat(r.diasMedios()).isNull();
        assertThat(r.dias()).isEmpty();
    }

    @Test
    void oDiaEContadoNoFusoDaLoja() {
        // 01:30 UTC de 4/12 ainda é noite de 3/12 em São Paulo (UTC-3)
        Lancamento noite = l(TipoLancamento.AVISTA, 700, Instant.parse("2026-12-04T01:30:00Z"));

        ResumoMes r = CalculadoraDeResumo.calcular(List.of(noite), DEZEMBRO, FUSO);

        assertThat(r.dias().getFirst().dia()).isEqualTo(LocalDate.of(2026, 12, 3));
    }
}
