package br.com.caderneta.lancamentos.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** Regras de validação de um lançamento novo. */
class LancamentoTest {

    private static final Instant AGORA = Instant.parse("2026-12-08T12:00:00Z");
    private static final UUID CLIENTE = UUID.randomUUID();

    private static LancamentoExcecao erroDe(UUID cliente, String tipo, Long valor, String descricao) {
        return (LancamentoExcecao) catchThrowable(() -> Lancamento.novo(cliente, tipo, valor, descricao, null, AGORA));
    }

    private static Throwable catchThrowable(Runnable r) {
        try {
            r.run();
            return null;
        } catch (RuntimeException e) {
            return e;
        }
    }

    @Test
    void fiadoValidoUsaAgoraQuandoNaoTemData() {
        Lancamento l = Lancamento.novo(CLIENTE, "fiado", 1500L, "  pão  ", null, AGORA);

        assertThat(l.tipo()).isEqualTo(TipoLancamento.FIADO);
        assertThat(l.valor()).isEqualTo(1500);
        assertThat(l.descricao()).isEqualTo("pão");
        assertThat(l.data()).isEqualTo(AGORA);
        assertThat(l.id()).isNotNull();
    }

    @Test
    void vendaAVistaNaoTemCliente() {
        assertThat(Lancamento.novo(null, "avista", 800L, null, null, AGORA).clienteId()).isNull();
        assertThat(erroDe(CLIENTE, "avista", 800L, "").erros()).containsKey("cliente_id");
    }

    @Test
    void fiadoEPagamentoExigemCliente() {
        assertThat(erroDe(null, "fiado", 800L, "").erros()).containsKey("cliente_id");
        assertThat(erroDe(null, "pagamento", 800L, "").erros()).containsKey("cliente_id");
    }

    @Test
    void valorPrecisaSerPositivoEAteUmMilhao() {
        assertThat(erroDe(CLIENTE, "fiado", 0L, "").erros()).containsKey("valor");
        assertThat(erroDe(CLIENTE, "fiado", -5L, "").erros()).containsKey("valor");
        assertThat(erroDe(CLIENTE, "fiado", null, "").erros()).containsKey("valor");
        assertThat(erroDe(CLIENTE, "fiado", 100_000_001L, "").erros()).containsKey("valor");
        assertThat(Lancamento.novo(CLIENTE, "fiado", 100_000_000L, "", null, AGORA).valor()).isEqualTo(100_000_000L);
    }

    @Test
    void tipoDesconhecidoEDescricaoGrandeSaoRecusados() {
        assertThat(erroDe(CLIENTE, "roubo", 100L, "").erros()).containsKey("tipo");
        assertThat(erroDe(CLIENTE, null, 100L, "").erros()).containsKey("tipo");
        assertThat(erroDe(CLIENTE, "fiado", 100L, "x".repeat(101)).erros()).containsKey("descricao");
        assertThat(Lancamento.novo(CLIENTE, "fiado", 100L, "x".repeat(100), null, AGORA)).isNotNull();
    }

    @Test
    void devolveTodosOsErrosDeUmaVez() {
        assertThatThrownBy(() -> Lancamento.novo(null, "roubo", 0L, "x".repeat(200), null, AGORA))
                .isInstanceOfSatisfying(LancamentoExcecao.class, e ->
                        assertThat(e.erros()).containsKeys("tipo", "valor", "descricao"));
    }
}
