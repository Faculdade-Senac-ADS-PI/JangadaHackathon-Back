package br.com.caderneta.assistente.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.caderneta.assistente.dominio.Insights.AnaliseCliente;
import br.com.caderneta.assistente.dominio.Insights.ClienteInfo;
import br.com.caderneta.lancamentos.dominio.Lancamento;
import br.com.caderneta.lancamentos.dominio.TipoLancamento;

/** Regras do assistente: risco, prioridade, "quem cobrar hoje" e a explicação em português simples. */
class AssistenteTest {

    private static final Instant AGORA = Instant.parse("2026-12-08T15:00:00Z");
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private static Instant atras(int dias) {
        return AGORA.minus(Duration.ofDays(dias)).minusSeconds(3600);
    }

    private static ClienteInfo cliente(String nome, String telefone) {
        return new ClienteInfo(UUID.randomUUID(), nome, telefone);
    }

    private static Lancamento lanc(ClienteInfo c, int diasAtras, TipoLancamento tipo, long valor) {
        Instant data = atras(diasAtras);
        return new Lancamento(UUID.randomUUID(), c == null ? null : c.id(), tipo, valor, "", data, data);
    }

    private static AnaliseCliente analisar(ClienteInfo c, Lancamento... lancs) {
        return Assistente.analisarCliente(c, List.of(lancs), AGORA);
    }

    @Test
    void deveHaMaisDeUmMesEhCobrarJa() {
        ClienteInfo maria = cliente("Dona Maria", "85988887777");
        AnaliseCliente a = analisar(maria,
                lanc(maria, 40, TipoLancamento.FIADO, 2350), lanc(maria, 33, TipoLancamento.FIADO, 1200),
                lanc(maria, 20, TipoLancamento.PAGAMENTO, 1500));

        assertThat(a.risco()).isEqualTo(Risco.COBRAR_JA);
        assertThat(a.saldo()).isEqualTo(2050);
        assertThat(a.diasEmAberto()).isEqualTo(40);
        assertThat(a.porque()).isEqualTo("Deve R$ 20,50 há 40 dias, mais de um mês.");
        assertThat(a.sugestao()).isEqualTo("Chame no WhatsApp hoje.");
    }

    @Test
    void semTelefoneASugestaoEhFalarPessoalmente() {
        ClienteInfo ze = cliente("Seu Zé", "");
        assertThat(analisar(ze, lanc(ze, 31, TipoLancamento.FIADO, 1000)).sugestao())
                .isEqualTo("Fale com a pessoa hoje.");
    }

    @Test
    void entreQuinzeETrintaDiasEhAtencao() {
        ClienteInfo c = cliente("Carla", "");
        AnaliseCliente a = analisar(c, lanc(c, 15, TipoLancamento.FIADO, 3000));

        assertThat(a.risco()).isEqualTo(Risco.ATENCAO);
        assertThat(a.porque()).isEqualTo("Deve R$ 30,00 há 15 dias, já está passando da hora.");
    }

    @Test
    void quemCostumaDemorarEhCobradoMaisCedo() {
        ClienteInfo c = cliente("Lento", "");
        // pagou um fiado em 25 dias; agora deve há 16 dias
        AnaliseCliente a = analisar(c,
                lanc(c, 60, TipoLancamento.FIADO, 1000), lanc(c, 35, TipoLancamento.PAGAMENTO, 1000),
                lanc(c, 16, TipoLancamento.FIADO, 500));

        assertThat(a.risco()).isEqualTo(Risco.COBRAR_JA);
        assertThat(a.porque()).isEqualTo("Costuma demorar 25 dias para pagar e já faz 16 dias.");
    }

    @Test
    void dividaAltaSemNuncaTerPagoNada_apos7Dias_eAtencao() {
        ClienteInfo c = cliente("Novo", "");
        AnaliseCliente a = analisar(c, lanc(c, 8, TipoLancamento.FIADO, 25000));

        assertThat(a.risco()).isEqualTo(Risco.ATENCAO);
        assertThat(a.porque()).isEqualTo("Deve R$ 250,00 e ainda não pagou nada.");
    }

    @Test
    void fiadoRecenteEQuemNaoDeveNadaSaoBonsPagadores() {
        ClienteInfo novo = cliente("Pedrinho", "");
        assertThat(analisar(novo, lanc(novo, 2, TipoLancamento.FIADO, 650))).satisfies(a -> {
            assertThat(a.risco()).isEqualTo(Risco.BOM_PAGADOR);
            assertThat(a.porque()).isEqualTo("Fiado novo, de 2 dias.");
        });

        ClienteInfo hoje = cliente("Hoje", "");
        assertThat(analisar(hoje, lanc(hoje, 0, TipoLancamento.FIADO, 300)).porque()).isEqualTo("Fiado de hoje.");

        ClienteInfo quitado = cliente("Carla", "");
        AnaliseCliente q = analisar(quitado, lanc(quitado, 9, TipoLancamento.FIADO, 1800),
                lanc(quitado, 3, TipoLancamento.PAGAMENTO, 1800));
        assertThat(q.risco()).isEqualTo(Risco.BOM_PAGADOR);
        assertThat(q.saldo()).isZero();
        assertThat(q.diasEmAberto()).isNull();
        assertThat(q.porque()).isEqualTo("Não deve nada.");

        ClienteInfo semMovimento = cliente("Ninguém", "");
        assertThat(analisar(semMovimento).risco()).isEqualTo(Risco.BOM_PAGADOR);
    }

    @Test
    void bomHistoricoApareceNaExplicacao() {
        ClienteInfo c = cliente("Pontual", "");
        AnaliseCliente a = analisar(c, lanc(c, 40, TipoLancamento.FIADO, 1000), lanc(c, 35, TipoLancamento.PAGAMENTO, 1000),
                lanc(c, 3, TipoLancamento.FIADO, 500));

        assertThat(a.risco()).isEqualTo(Risco.BOM_PAGADOR);
        assertThat(a.porque()).isEqualTo("Costuma pagar em 5 dias.");
    }

    @Test
    void prioridadeCresceComValorIdadeEHistorico() {
        ClienteInfo pouco = cliente("Pouco", "");
        ClienteInfo muito = cliente("Muito", "");

        int baixa = analisar(pouco, lanc(pouco, 20, TipoLancamento.FIADO, 500)).prioridade();
        int alta = analisar(muito, lanc(muito, 50, TipoLancamento.FIADO, 30000)).prioridade();

        assertThat(alta).isGreaterThan(baixa);
        assertThat(alta).isEqualTo(40 + 40 + 10); // valor no teto + idade no teto + nunca pagou nada
        assertThat(alta).isLessThanOrEqualTo(100);
    }

    @Test
    void quemCobrarHojeVemPriorizadoELimitadoACinco() {
        ClienteInfo maria = cliente("Dona Maria", "85988887777");
        ClienteInfo lucia = cliente("Tia Lúcia", "85977776666");
        ClienteInfo carla = cliente("Carla", "85999990000");
        ClienteInfo pedrinho = cliente("Pedrinho", "");
        List<Lancamento> lancs = new ArrayList<>(List.of(
                lanc(maria, 40, TipoLancamento.FIADO, 2350), lanc(maria, 33, TipoLancamento.FIADO, 1200),
                lanc(maria, 20, TipoLancamento.PAGAMENTO, 1500),
                lanc(lucia, 35, TipoLancamento.FIADO, 6000), lanc(lucia, 6, TipoLancamento.PAGAMENTO, 2000),
                lanc(carla, 9, TipoLancamento.FIADO, 1800), lanc(carla, 3, TipoLancamento.PAGAMENTO, 1800),
                lanc(pedrinho, 2, TipoLancamento.FIADO, 650)));

        Insights i = Assistente.analisar(List.of(maria, lucia, carla, pedrinho), lancs, AGORA, FUSO);

        // empate em prioridade: o maior valor vem primeiro
        assertThat(i.cobrarHoje()).extracting(a -> a.cliente().nome()).containsExactly("Tia Lúcia", "Dona Maria");
        assertThat(i.cobrarHoje()).allSatisfy(a -> assertThat(a.porque()).isNotBlank());
        // a lista completa traz todos, do mais urgente para o menos urgente
        assertThat(i.clientes()).extracting(a -> a.cliente().nome())
                .containsExactly("Tia Lúcia", "Dona Maria", "Pedrinho", "Carla");
        assertThat(i.clientes()).extracting(AnaliseCliente::risco)
                .containsExactly(Risco.COBRAR_JA, Risco.COBRAR_JA, Risco.BOM_PAGADOR, Risco.BOM_PAGADOR);

        List<ClienteInfo> muitos = new ArrayList<>();
        List<Lancamento> deMuitos = new ArrayList<>();
        for (int n = 0; n < 8; n++) {
            ClienteInfo c = cliente("Cliente " + n, "");
            muitos.add(c);
            deMuitos.add(lanc(c, 40 + n, TipoLancamento.FIADO, 1000));
        }
        assertThat(Assistente.analisar(muitos, deMuitos, AGORA, FUSO).cobrarHoje()).hasSize(5);
    }

    @Test
    void resumoDoMesExplicaAsVendasEOQueFaltaReceber() {
        ClienteInfo c = cliente("Dona Maria", "");
        List<Lancamento> lancs = List.of(
                lanc(c, 5, TipoLancamento.FIADO, 3000),
                lanc(null, 4, TipoLancamento.AVISTA, 1000),
                lanc(c, 3, TipoLancamento.PAGAMENTO, 1000));

        Insights.ResumoDoMes r = Assistente.analisar(List.of(c), lancs, AGORA, FUSO).resumoMes();

        assertThat(r.mes().getMonthValue()).isEqualTo(12);
        assertThat(r.vendido()).isEqualTo(4000);
        assertThat(r.entrou()).isEqualTo(2000);
        assertThat(r.aReceber()).isEqualTo(2000);
        assertThat(r.frase()).isEqualTo("Neste mês você vendeu R$ 40,00: R$ 10,00 à vista e R$ 30,00 no fiado.");
        assertThat(r.destaques()).extracting(Insights.Destaque::titulo)
                .contains("Entrou no caixa: R$ 20,00", "Falta receber: R$ 20,00", "Você recebeu 33% do fiado",
                        "Mais da metade das vendas foi no fiado");
        assertThat(r.destaques()).allSatisfy(d -> assertThat(d.porque()).isNotBlank());
    }

    @Test
    void mesSemVendasDizIssoEmUmaFrase() {
        Insights.ResumoDoMes r = Assistente.analisar(List.of(), List.of(), AGORA, FUSO).resumoMes();

        assertThat(r.frase()).isEqualTo("Neste mês você ainda não anotou nenhuma venda.");
        assertThat(r.destaques()).isEmpty();
    }
}
