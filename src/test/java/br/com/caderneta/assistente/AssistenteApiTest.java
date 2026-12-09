package br.com.caderneta.assistente;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import br.com.caderneta.TesteApi;

/** GET /assistente/insights pela API (as regras em si são testadas em Java puro). */
class AssistenteApiTest extends TesteApi {

    private static String haDias(int dias) {
        return Instant.now().minus(Duration.ofDays(dias)).toString();
    }

    @Test
    void quemCobrarHojeVemPriorizadoComOPorque() throws Exception {
        Sessao loja = criarLoja();
        String lucia = criarCliente(loja, "Tia Lúcia");
        String maria = criarCliente(loja, "Dona Maria");
        String pedrinho = criarCliente(loja, "Pedrinho");
        String carla = criarCliente(loja, "Carla");
        lancar(loja, lucia, "fiado", 6000, haDias(35));
        lancar(loja, lucia, "pagamento", 2000, haDias(6));
        lancar(loja, maria, "fiado", 2350, haDias(40));
        lancar(loja, maria, "fiado", 1200, haDias(33));
        lancar(loja, maria, "pagamento", 1500, haDias(20));
        lancar(loja, pedrinho, "fiado", 650, haDias(2));
        lancar(loja, carla, "fiado", 1800, haDias(9));
        lancar(loja, carla, "pagamento", 1800, haDias(3));

        getComo("/api/v1/assistente/insights", loja).andExpect(status().isOk())
                .andExpect(jsonPath("$.gerado_em").isNotEmpty())
                .andExpect(jsonPath("$.cobrar_hoje.length()").value(2))
                .andExpect(jsonPath("$.cobrar_hoje[0].nome").value("Tia Lúcia"))
                .andExpect(jsonPath("$.cobrar_hoje[0].cliente_id").value(lucia))
                .andExpect(jsonPath("$.cobrar_hoje[0].saldo").value(4000))
                .andExpect(jsonPath("$.cobrar_hoje[0].dias_em_aberto").value(35))
                .andExpect(jsonPath("$.cobrar_hoje[0].risco").value("cobrar_ja"))
                .andExpect(jsonPath("$.cobrar_hoje[0].rotulo_risco").value("Cobrar já"))
                .andExpect(jsonPath("$.cobrar_hoje[0].porque").value("Deve R$ 40,00 há 35 dias, mais de um mês."))
                .andExpect(jsonPath("$.cobrar_hoje[0].sugestao").isNotEmpty())
                .andExpect(jsonPath("$.cobrar_hoje[1].nome").value("Dona Maria"))
                // lista completa: do mais urgente ao menos urgente, cada um com o porquê
                .andExpect(jsonPath("$.clientes.length()").value(4))
                .andExpect(jsonPath("$.clientes[2].nome").value("Pedrinho"))
                .andExpect(jsonPath("$.clientes[2].risco").value("bom_pagador"))
                .andExpect(jsonPath("$.clientes[3].nome").value("Carla"))
                .andExpect(jsonPath("$.clientes[3].porque").value("Não deve nada."))
                .andExpect(jsonPath("$.clientes[3].dias_em_aberto").doesNotExist());
    }

    @Test
    void resumoDoMesVemEmFrasesSimples() throws Exception {
        Sessao loja = criarLoja();
        String maria = criarCliente(loja, "Maria");
        lancar(loja, maria, "fiado", 3000, Instant.now().toString());
        lancar(loja, null, "avista", 1000, Instant.now().toString());

        getComo("/api/v1/assistente/insights", loja)
                .andExpect(jsonPath("$.resumo_mes.vendido").value(4000))
                .andExpect(jsonPath("$.resumo_mes.a_receber").value(3000))
                .andExpect(jsonPath("$.resumo_mes.frase").value("Neste mês você vendeu R$ 40,00: R$ 10,00 à vista e R$ 30,00 no fiado."))
                .andExpect(jsonPath("$.resumo_mes.destaques[0].titulo").isNotEmpty())
                .andExpect(jsonPath("$.resumo_mes.destaques[0].porque").isNotEmpty());
    }

    @Test
    void lojaSemMovimentoTemListasVazias() throws Exception {
        Sessao loja = criarLoja();
        getComo("/api/v1/assistente/insights", loja).andExpect(status().isOk())
                .andExpect(jsonPath("$.cobrar_hoje.length()").value(0))
                .andExpect(jsonPath("$.clientes.length()").value(0))
                .andExpect(jsonPath("$.resumo_mes.frase").value("Neste mês você ainda não anotou nenhuma venda."));
    }
}
