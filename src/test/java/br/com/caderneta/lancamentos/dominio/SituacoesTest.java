package br.com.caderneta.lancamentos.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** Regra central do caderno em Java puro: pagamentos abatem os fiados mais antigos primeiro (FIFO). */
class SituacoesTest {

    private static final Instant ZERO = Instant.parse("2026-01-01T00:00:00Z");
    private static final UUID CLIENTE = UUID.randomUUID();

    private static Instant dia(long dias) {
        return ZERO.plus(Duration.ofDays(dias));
    }

    private static Lancamento lanc(TipoLancamento tipo, long valor, Instant data) {
        return new Lancamento(UUID.randomUUID(), tipo == TipoLancamento.AVISTA ? null : CLIENTE, tipo, valor, "", data,
                data);
    }

    @Test
    void pagamentoAbateOsFiadosMaisAntigosPrimeiro() {
        Lancamento f1 = lanc(TipoLancamento.FIADO, 1000, dia(10));
        Lancamento f2 = lanc(TipoLancamento.FIADO, 500, dia(20));
        Lancamento p = lanc(TipoLancamento.PAGAMENTO, 1000, dia(25));

        SituacaoCliente s = Situacoes.calcular(List.of(f2, p, f1)); // fora de ordem de propósito

        assertThat(s.saldo()).isEqualTo(500);
        assertThat(s.desde()).isEqualTo(dia(20));
        assertThat(s.prazos()).hasSize(1);
        assertThat(s.prazos().getFirst().dias()).isEqualTo(15.0);
        assertThat(s.prazos().getFirst().pagoEm()).isEqualTo(dia(25));
        assertThat(s.falta()).containsEntry(f1.id(), 0L).containsEntry(f2.id(), 500L);
        assertThat(s.ultimo()).isEqualTo(dia(25));
    }

    @Test
    void pagamentoParcialDescontaSoDoFiadoMaisAntigo() {
        Lancamento f1 = lanc(TipoLancamento.FIADO, 10000, dia(7));
        Lancamento f2 = lanc(TipoLancamento.FIADO, 300, dia(7).plusSeconds(3600));
        Lancamento p = lanc(TipoLancamento.PAGAMENTO, 5000, dia(7).plusSeconds(7200));

        SituacaoCliente s = Situacoes.calcular(List.of(f1, f2, p));

        assertThat(s.saldo()).isEqualTo(5300);
        assertThat(s.desde()).isEqualTo(f1.data()); // o fiado mais antigo continua em aberto
        assertThat(s.prazos()).isEmpty();
        assertThat(s.faltaDe(f1)).isEqualTo(5000);
        assertThat(s.faltaDe(f2)).isEqualTo(300);
    }

    @Test
    void pagamentoGrandeAtravessaVariosFiados() {
        Lancamento f1 = lanc(TipoLancamento.FIADO, 300, dia(1));
        Lancamento f2 = lanc(TipoLancamento.FIADO, 400, dia(2));
        Lancamento f3 = lanc(TipoLancamento.FIADO, 500, dia(3));
        Lancamento p = lanc(TipoLancamento.PAGAMENTO, 800, dia(10));

        SituacaoCliente s = Situacoes.calcular(List.of(f1, f2, f3, p));

        assertThat(s.saldo()).isEqualTo(400);
        assertThat(s.desde()).isEqualTo(dia(3));
        assertThat(s.faltaDe(f3)).isEqualTo(400);
        assertThat(s.prazos()).extracting(SituacaoCliente.Prazo::dias).containsExactly(9.0, 8.0);
    }

    @Test
    void quemPagouAMaisFicaComSaldoNegativoEZeroDeDivida() {
        SituacaoCliente s = Situacoes.calcular(List.of(
                lanc(TipoLancamento.FIADO, 500, dia(1)), lanc(TipoLancamento.PAGAMENTO, 800, dia(2))));

        assertThat(s.saldo()).isEqualTo(-300);
        assertThat(s.desde()).isNull();
    }

    @Test
    void clienteQuitadoNaoTemDesdeEClienteSemLancamentosEhVazio() {
        SituacaoCliente quitado = Situacoes.calcular(List.of(
                lanc(TipoLancamento.FIADO, 500, dia(1)), lanc(TipoLancamento.PAGAMENTO, 500, dia(4))));
        assertThat(quitado.saldo()).isZero();
        assertThat(quitado.desde()).isNull();
        assertThat(quitado.prazos()).hasSize(1);

        assertThat(Situacoes.calcular(List.of())).isEqualTo(SituacaoCliente.VAZIA);
    }

    @Test
    void vendaAVistaNaoEntraNoSaldo() {
        SituacaoCliente s = Situacoes.calcular(List.of(
                lanc(TipoLancamento.FIADO, 500, dia(1)), lanc(TipoLancamento.AVISTA, 9999, dia(2))));
        assertThat(s.saldo()).isEqualTo(500);
    }

    @Test
    void porClienteSeparaAsContasENaoCalculaAVista() {
        UUID outro = UUID.randomUUID();
        Lancamento deOutro = new Lancamento(UUID.randomUUID(), outro, TipoLancamento.FIADO, 700, "", dia(1), dia(1));

        var mapa = Situacoes.porCliente(List.of(
                lanc(TipoLancamento.FIADO, 500, dia(1)), deOutro, lanc(TipoLancamento.AVISTA, 100, dia(1))));

        assertThat(mapa).hasSize(2);
        assertThat(mapa.get(CLIENTE).saldo()).isEqualTo(500);
        assertThat(mapa.get(outro).saldo()).isEqualTo(700);
    }
}
