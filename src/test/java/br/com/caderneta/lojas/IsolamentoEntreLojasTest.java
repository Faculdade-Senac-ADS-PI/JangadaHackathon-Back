package br.com.caderneta.lojas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.caderneta.TesteApi;
import tools.jackson.databind.JsonNode;

/** Cada loja só enxerga os próprios dados: a de outra loja "não existe" (404), nunca 403. */
class IsolamentoEntreLojasTest extends TesteApi {

    @Test
    void lojaNaoVeNemMexeNosClientesDeOutra() throws Exception {
        Sessao a = criarLoja();
        Sessao b = criarLoja();
        String clienteDaA = criarCliente(a, "Cliente da A");
        criarCliente(b, "Cliente da B");

        getComo("/api/v1/clientes", b).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nome").value("Cliente da B"));
        getComo("/api/v1/clientes/" + clienteDaA, b).andExpect(status().isNotFound());
        putJson("/api/v1/clientes/" + clienteDaA, mapa("nome", "Hackeado"), b).andExpect(status().isNotFound());
        deleteComo("/api/v1/clientes/" + clienteDaA, b).andExpect(status().isNotFound());
        getComo("/api/v1/clientes/" + clienteDaA + "/lancamentos", b).andExpect(status().isNotFound());

        // a A continua com o cliente intacto
        getComo("/api/v1/clientes/" + clienteDaA, a).andExpect(jsonPath("$.nome").value("Cliente da A"));
    }

    @Test
    void lojaNaoLancaNemDesfazNaContaDeOutra() throws Exception {
        Sessao a = criarLoja();
        Sessao b = criarLoja();
        String clienteDaA = criarCliente(a, "Cliente da A");
        JsonNode fiadoDaA = lancar(a, clienteDaA, "fiado", 5000, "2026-12-01T12:00:00Z");

        // lançar no cliente de outra loja: o cliente "não existe" para a B
        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "valor", 100, "cliente_id", clienteDaA), b)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.cliente_id[0]").value("Cliente não encontrado."));
        // desfazer o lançamento de outra loja
        deleteComo("/api/v1/lancamentos/" + fiadoDaA.get("id").asString(), b).andExpect(status().isNotFound());

        getComo("/api/v1/clientes/" + clienteDaA, a).andExpect(jsonPath("$.saldo").value(5000));
        assertThat(jdbc.queryForObject("select count(*) from lancamentos where removido", Integer.class)).isZero();
    }

    @Test
    void relatorioEAssistenteSoContamOsDadosDaPropriaLoja() throws Exception {
        Sessao a = criarLoja();
        Sessao b = criarLoja();
        String clienteDaA = criarCliente(a, "Cliente da A");
        lancar(a, clienteDaA, "fiado", 5000, "2026-12-01T12:00:00Z");
        lancar(a, null, "avista", 7000, "2026-12-02T12:00:00Z");

        getComo("/api/v1/relatorios/mes?ano=2026&mes=12", b)
                .andExpect(jsonPath("$.vendido").value(0)).andExpect(jsonPath("$.a_receber").value(0))
                .andExpect(jsonPath("$.dias.length()").value(0));
        getComo("/api/v1/assistente/insights", b)
                .andExpect(jsonPath("$.clientes.length()").value(0)).andExpect(jsonPath("$.cobrar_hoje.length()").value(0));
        getComo("/api/v1/relatorios/mes?ano=2026&mes=12", a).andExpect(jsonPath("$.vendido").value(12000));
    }

    @Test
    void semTokenNenhumaRotaDeDadosAbre() throws Exception {
        for (String url : new String[] {"/api/v1/loja", "/api/v1/clientes", "/api/v1/clientes/" + UUID.randomUUID(),
                "/api/v1/clientes/" + UUID.randomUUID() + "/lancamentos", "/api/v1/relatorios/mes",
                "/api/v1/assistente/insights"}) {
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url))
                    .andExpect(status().isUnauthorized());
        }
        postJsonSemLogin("/api/v1/lancamentos");
        postJsonSemLogin("/api/v1/clientes");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/lancamentos/" + UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    private void postJsonSemLogin(String url) throws Exception {
        postJson(url, mapa("tipo", "avista", "valor", 100)).andExpect(status().isUnauthorized());
    }
}
