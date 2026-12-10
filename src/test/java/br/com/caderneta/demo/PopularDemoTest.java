package br.com.caderneta.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import br.com.caderneta.TesteApi;
import tools.jackson.databind.JsonNode;

/** O comando de demonstração: cria a "Mercearia Exemplo", é idempotente e remove só o que criou. */
class PopularDemoTest extends TesteApi {

    @Autowired
    PopularDemo demo;

    private Sessao entrarNaDemo(String pin) throws Exception {
        JsonNode corpo = ler(postJson("/api/v1/auth/login", mapa("codigo", PopularDemo.CODIGO_DEMO, "pin", pin))
                .andExpect(status().isOk()));
        return new Sessao(PopularDemo.CODIGO_DEMO, corpo.get("access").asString(), corpo.get("refresh").asString());
    }

    @Test
    void criaALojaDemoComOsMesmosDadosDoApp() throws Exception {
        assertThat(demo.popular("1234")).isEqualTo(33); // 11 do fiado + 22 vendas à vista

        Sessao loja = entrarNaDemo("1234");
        getComo("/api/v1/loja", loja).andExpect(jsonPath("$.nome").value("Mercearia Exemplo"));

        JsonNode clientes = ler(getComo("/api/v1/clientes", loja).andExpect(status().isOk()));
        assertThat(clientes).hasSize(5);
        assertThat(clientes.valueStream().map(c -> c.get("nome").asString()))
                .containsExactly("Carla", "Dona Maria", "Pedrinho", "Seu Zé da Oficina", "Tia Lúcia");
        long totalDevido = clientes.valueStream().mapToLong(c -> Math.max(0, c.get("saldo").asLong())).sum();
        assertThat(totalDevido).isEqualTo(12390); // à vista não entra no saldo dos clientes

        getComo("/api/v1/clientes", loja)
                .andExpect(jsonPath("$[0].saldo").value(0))        // Carla pagou tudo
                .andExpect(jsonPath("$[1].saldo").value(2050))     // Dona Maria
                .andExpect(jsonPath("$[2].saldo").value(950))      // Pedrinho
                .andExpect(jsonPath("$[3].saldo").value(5390))     // Seu Zé
                .andExpect(jsonPath("$[4].saldo").value(4000));    // Tia Lúcia

        // tabela de preços de exemplo, com variantes do mesmo produto
        getComo("/api/v1/produtos", loja)
                .andExpect(jsonPath("$.length()").value(14))
                .andExpect(jsonPath("$[?(@.nome == 'Arroz' && @.variante == '5 kg')].preco").value(2800));

        // o assistente manda cobrar quem deve há mais de um mês
        getComo("/api/v1/assistente/insights", loja)
                .andExpect(jsonPath("$.cobrar_hoje.length()").value(2))
                .andExpect(jsonPath("$.cobrar_hoje[0].nome").value("Tia Lúcia"))
                .andExpect(jsonPath("$.cobrar_hoje[1].nome").value("Dona Maria"));
    }

    @Test
    void rodarDeNovoNaoDuplicaEORemoverApagaTudo() throws Exception {
        assertThat(demo.popular()).isEqualTo(33);
        assertThat(demo.popular()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from produtos", Integer.class)).isEqualTo(14);
        assertThat(jdbc.queryForObject("select count(*) from lojas where codigo = ?", Integer.class,
                PopularDemo.CODIGO_DEMO)).isEqualTo(1);

        assertThat(demo.remover()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from lojas", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from clientes", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from lancamentos", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from produtos", Integer.class)).isZero();
        assertThat(demo.remover()).isZero();
    }

    @Test
    void lojaDemoAntigaGanhaATabelaDePrecosUmaVez() throws Exception {
        assertThat(demo.popular()).isEqualTo(33);
        jdbc.update("delete from produtos"); // como a demo criada antes da tabela de preços
        assertThat(demo.popular()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from produtos", Integer.class)).isEqualTo(14);
        assertThat(demo.popular()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from produtos", Integer.class)).isEqualTo(14);
    }

    @Test
    void removerNaoMexeNasLojasReais() throws Exception {
        Sessao real = criarLoja();
        criarCliente(real, "Cliente real");
        demo.popular();

        demo.remover();

        getComo("/api/v1/clientes", real).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void oPinDaDemoEBcryptEPodeSerEscolhido() throws Exception {
        demo.popular("987654");
        assertThat(jdbc.queryForObject("select pin_hash from lojas where codigo = ?", String.class,
                PopularDemo.CODIGO_DEMO)).startsWith("$2");
        postJson("/api/v1/auth/login", mapa("codigo", PopularDemo.CODIGO_DEMO, "pin", "1234"))
                .andExpect(status().isUnauthorized());
        entrarNaDemo("987654");
    }
}
