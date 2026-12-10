package br.com.caderneta.lancamentos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import br.com.caderneta.TesteApi;
import tools.jackson.databind.JsonNode;

/** O fluxo principal da Caderneta, de ponta a ponta: fiado, pagamento, saldo e desfazer. */
class LancamentoTest extends TesteApi {

    @Test
    void fluxoFiadoPagamentoESaldo() throws Exception {
        Sessao loja = criarLoja();
        String maria = criarCliente(loja, "Dona Maria");

        // dois fiados: o saldo sobe
        JsonNode f1 = lancar(loja, maria, "fiado", 10000, "2026-12-01T12:00:00Z");
        assertThat(f1.get("saldo_cliente").asLong()).isEqualTo(10000);
        assertThat(f1.get("falta").asLong()).isEqualTo(10000);
        assertThat(f1.get("tipo").asString()).isEqualTo("fiado");
        JsonNode f2 = lancar(loja, maria, "fiado", 3000, "2026-12-03T12:00:00Z");
        assertThat(f2.get("saldo_cliente").asLong()).isEqualTo(13000);

        // pagamento parcial abate o fiado mais antigo primeiro
        JsonNode pag = lancar(loja, maria, "pagamento", 6000, "2026-12-05T12:00:00Z");
        assertThat(pag.get("saldo_cliente").asLong()).isEqualTo(7000);
        assertThat(pag.get("falta").isNull()).isTrue();

        getComo("/api/v1/clientes", loja)
                .andExpect(jsonPath("$[0].saldo").value(7000))
                .andExpect(jsonPath("$[0].desde").value("2026-12-01T12:00:00Z"));

        // extrato: mais recente primeiro, com quanto falta de cada fiado
        getComo("/api/v1/clientes/" + maria + "/lancamentos", loja).andExpect(status().isOk())
                .andExpect(jsonPath("$.cliente_id").value(maria))
                .andExpect(jsonPath("$.saldo").value(7000))
                .andExpect(jsonPath("$.desde").value("2026-12-01T12:00:00Z"))
                .andExpect(jsonPath("$.lancamentos.length()").value(3))
                .andExpect(jsonPath("$.lancamentos[0].tipo").value("pagamento"))
                .andExpect(jsonPath("$.lancamentos[1].id").value(f2.get("id").asString()))
                .andExpect(jsonPath("$.lancamentos[1].falta").value(3000))
                .andExpect(jsonPath("$.lancamentos[2].id").value(f1.get("id").asString()))
                .andExpect(jsonPath("$.lancamentos[2].falta").value(4000));

        // quitando o resto, o cliente não deve mais nada e não tem mais "desde"
        lancar(loja, maria, "pagamento", 7000, "2026-12-06T12:00:00Z");
        getComo("/api/v1/clientes/" + maria, loja)
                .andExpect(jsonPath("$.saldo").value(0)).andExpect(jsonPath("$.desde").doesNotExist());
    }

    @Test
    void desfazerVoltaOSaldoAoQueEra() throws Exception {
        Sessao loja = criarLoja();
        String maria = criarCliente(loja, "Maria");
        JsonNode f1 = lancar(loja, maria, "fiado", 5000, "2026-12-01T12:00:00Z");
        lancar(loja, maria, "fiado", 3000, "2026-12-02T12:00:00Z");
        JsonNode pag = lancar(loja, maria, "pagamento", 5000, "2026-12-03T12:00:00Z");

        // desfazer o pagamento: tudo volta a ser devido, e a dívida mais antiga volta a ser a de 1/12
        deleteComo("/api/v1/lancamentos/" + pag.get("id").asString(), loja).andExpect(status().isNoContent());
        getComo("/api/v1/clientes/" + maria, loja)
                .andExpect(jsonPath("$.saldo").value(8000))
                .andExpect(jsonPath("$.desde").value("2026-12-01T12:00:00Z"));
        getComo("/api/v1/clientes/" + maria + "/lancamentos", loja).andExpect(jsonPath("$.lancamentos.length()").value(2));

        // desfazer o fiado mais antigo
        deleteComo("/api/v1/lancamentos/" + f1.get("id").asString(), loja).andExpect(status().isNoContent());
        getComo("/api/v1/clientes/" + maria, loja)
                .andExpect(jsonPath("$.saldo").value(3000))
                .andExpect(jsonPath("$.desde").value("2026-12-02T12:00:00Z"));

        // desfazer de novo (ou um id que não existe) é 404
        deleteComo("/api/v1/lancamentos/" + f1.get("id").asString(), loja).andExpect(status().isNotFound());
        deleteComo("/api/v1/lancamentos/" + java.util.UUID.randomUUID(), loja).andExpect(status().isNotFound());
    }

    @Test
    void vendaAVistaNaoTemClienteENaoMexeEmSaldo() throws Exception {
        Sessao loja = criarLoja();
        String maria = criarCliente(loja, "Maria");
        lancar(loja, maria, "fiado", 1000, "2026-12-01T12:00:00Z");

        JsonNode venda = lancar(loja, null, "avista", 2500, "2026-12-02T12:00:00Z");

        assertThat(venda.get("cliente_id").isNull()).isTrue();
        assertThat(venda.get("saldo_cliente").isNull()).isTrue();
        getComo("/api/v1/clientes/" + maria, loja).andExpect(jsonPath("$.saldo").value(1000));
    }

    @Test
    void dataEhOpcionalEDescricaoFicaLimpa() throws Exception {
        Sessao loja = criarLoja();
        String maria = criarCliente(loja, "Maria");

        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "valor", 990, "cliente_id", maria,
                "descricao", "  Arroz e feijão "), loja)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.descricao").value("Arroz e feijão"))
                .andExpect(jsonPath("$.data").isNotEmpty())
                .andExpect(jsonPath("$.valor").value(990));
    }

    @Test
    void validaOsCamposDoLancamento() throws Exception {
        Sessao loja = criarLoja();
        String maria = criarCliente(loja, "Maria");

        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "valor", 0, "cliente_id", maria), loja)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value(true))
                .andExpect(jsonPath("$.status_code").value(400))
                .andExpect(jsonPath("$.mensagem").value("Erro de validacao"))
                .andExpect(jsonPath("$.detalhes.valor[0]").value("O valor precisa ser maior que zero."));
        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "valor", -10, "cliente_id", maria), loja)
                .andExpect(status().isBadRequest());
        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "valor", 100_000_001, "cliente_id", maria), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.valor").exists());
        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "valor", 100_000_000, "cliente_id", maria), loja)
                .andExpect(status().isCreated());
        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "valor", "abc", "cliente_id", maria), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.valor[0]").value("Informe um número inteiro."));
        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "valor", 15.5, "cliente_id", maria), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.valor").exists());
        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "cliente_id", maria), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.valor").exists());
        postJson("/api/v1/lancamentos", mapa("tipo", "roubo", "valor", 100, "cliente_id", maria), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.tipo[0]").value("Use fiado, pagamento ou avista."));
        postJson("/api/v1/lancamentos", mapa("valor", 100, "cliente_id", maria), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.tipo").exists());
        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "valor", 100), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.cliente_id[0]").value("Escolha o cliente."));
        postJson("/api/v1/lancamentos", mapa("tipo", "pagamento", "valor", 100), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.cliente_id").exists());
        postJson("/api/v1/lancamentos", mapa("tipo", "avista", "valor", 100, "cliente_id", maria), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.cliente_id[0]").value("Venda à vista não tem cliente."));
        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "valor", 100, "cliente_id", maria, "descricao", "x".repeat(101)), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.descricao").exists());
        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "valor", 100, "cliente_id", "nao-uuid"), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.cliente_id[0]").value("Identificador inválido."));
        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "valor", 100, "cliente_id", java.util.UUID.randomUUID().toString()), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.cliente_id[0]").value("Cliente não encontrado."));
        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "valor", 100, "cliente_id", maria, "data", "ontem"), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.data").exists());
        postJson("/api/v1/lancamentos", mapa("tipo", "avista", "valor", 100, "data", "2026-12-01T09:00:00-03:00"), loja)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data").value("2026-12-01T12:00:00Z"));
    }

    @Test
    void oBancoTambemRecusaLancamentoInvalido() throws Exception {
        Sessao loja = criarLoja();
        String lojaId = jdbc.queryForObject("select id::text from lojas where codigo = ?", String.class, loja.codigo());
        String maria = criarCliente(loja, "Maria");

        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> jdbc.update("insert into lancamentos (id, loja_id, cliente_id, tipo, valor, data) "
                        + "values (gen_random_uuid(), ?::uuid, ?::uuid, 'avista', 100, now())", lojaId, maria));
    }

    @Test
    void corpoQuebradoOuTipoErradoNaoViraErro500() throws Exception {
        Sessao loja = criarLoja();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/lancamentos")
                        .header("Authorization", "Bearer " + loja.access())
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content("{quebrado"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.erro").value(true));
        postJson("/api/v1/lancamentos", mapa("tipo", 5, "valor", 100), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.tipo").exists());
        postJson("/api/v1/lancamentos", mapa("tipo", "avista", "valor", 100, "descricao", 7), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.descricao").exists());
    }
}
