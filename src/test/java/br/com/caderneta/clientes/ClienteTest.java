package br.com.caderneta.clientes;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import br.com.caderneta.TesteApi;

/** CRUD de clientes e a lista com saldo e "desde quando". */
class ClienteTest extends TesteApi {

    @Test
    void criaListaDetalhaEAtualiza() throws Exception {
        Sessao loja = criarLoja();

        String id = ler(postJson("/api/v1/clientes", mapa("nome", " Dona Maria ", "telefone", "85988887777"), loja)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Dona Maria"))
                .andExpect(jsonPath("$.telefone").value("85988887777"))
                .andExpect(jsonPath("$.saldo").value(0))
                .andExpect(jsonPath("$.desde").doesNotExist())).get("id").asString();

        getComo("/api/v1/clientes/" + id, loja).andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Dona Maria"));

        putJson("/api/v1/clientes/" + id, mapa("nome", "Maria José"), loja).andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Maria José"))
                .andExpect(jsonPath("$.telefone").value("85988887777")); // não enviado: fica como está
        putJson("/api/v1/clientes/" + id, mapa("telefone", ""), loja)
                .andExpect(jsonPath("$.telefone").value(""));

        getComo("/api/v1/clientes", loja).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
    }

    @Test
    void listaEmOrdemAlfabeticaSemDiferenciarMaiusculas() throws Exception {
        Sessao loja = criarLoja();
        criarCliente(loja, "carla");
        criarCliente(loja, "Zé");
        criarCliente(loja, "Ana");

        getComo("/api/v1/clientes", loja)
                .andExpect(jsonPath("$[0].nome").value("Ana"))
                .andExpect(jsonPath("$[1].nome").value("carla"))
                .andExpect(jsonPath("$[2].nome").value("Zé"));
    }

    @Test
    void validaNomeETelefone() throws Exception {
        Sessao loja = criarLoja();
        postJson("/api/v1/clientes", mapa("nome", "   "), loja).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value(true))
                .andExpect(jsonPath("$.detalhes.nome[0]").value("Este campo não pode ser em branco."));
        postJson("/api/v1/clientes", mapa(), loja).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.nome[0]").value("Este campo é obrigatório."));
        postJson("/api/v1/clientes", mapa("nome", "x".repeat(61)), loja).andExpect(status().isBadRequest());
        postJson("/api/v1/clientes", mapa("nome", "ok", "telefone", "9".repeat(31)), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.telefone").exists());
        postJson("/api/v1/clientes", mapa("nome", "x".repeat(60), "telefone", "9".repeat(30)), loja)
                .andExpect(status().isCreated());

        String id = criarCliente(loja, "Ok");
        putJson("/api/v1/clientes/" + id, mapa("nome", ""), loja).andExpect(status().isBadRequest());
    }

    @Test
    void apagarTiraOClienteDaListaEDeTodosOsCalculos() throws Exception {
        Sessao loja = criarLoja();
        String maria = criarCliente(loja, "Maria");
        String ze = criarCliente(loja, "Zé");
        lancar(loja, maria, "fiado", 5000, "2026-12-01T12:00:00Z");
        lancar(loja, ze, "fiado", 2000, "2026-12-02T12:00:00Z");

        deleteComo("/api/v1/clientes/" + maria, loja).andExpect(status().isNoContent());

        getComo("/api/v1/clientes", loja).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nome").value("Zé"));
        getComo("/api/v1/clientes/" + maria, loja).andExpect(status().isNotFound());
        getComo("/api/v1/clientes/" + maria + "/lancamentos", loja).andExpect(status().isNotFound());
        deleteComo("/api/v1/clientes/" + maria, loja).andExpect(status().isNotFound());
        // a conta dela também sai do relatório e do assistente
        getComo("/api/v1/relatorios/mes?ano=2026&mes=12", loja)
                .andExpect(jsonPath("$.fiado").value(2000)).andExpect(jsonPath("$.a_receber").value(2000));
        // e não dá para lançar para um cliente apagado
        postJson("/api/v1/lancamentos", mapa("tipo", "fiado", "valor", 100, "cliente_id", maria), loja)
                .andExpect(status().isBadRequest());
    }

    @Test
    void idMalformadoEh404() throws Exception {
        Sessao loja = criarLoja();
        getComo("/api/v1/clientes/nao-e-uuid", loja).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value(true)).andExpect(jsonPath("$.status_code").value(404));
    }

    @Test
    void listaTrazSaldoEDesdeQuandoOClienteDeve() throws Exception {
        Sessao loja = criarLoja();
        String maria = criarCliente(loja, "Maria");
        String carla = criarCliente(loja, "Carla");
        lancar(loja, maria, "fiado", 2350, "2026-11-01T12:00:00Z");
        lancar(loja, maria, "fiado", 1200, "2026-11-08T12:00:00Z");
        lancar(loja, maria, "pagamento", 1500, "2026-11-20T12:00:00Z");
        lancar(loja, carla, "fiado", 1800, "2026-11-25T12:00:00Z");
        lancar(loja, carla, "pagamento", 1800, "2026-11-28T12:00:00Z");

        getComo("/api/v1/clientes", loja)
                .andExpect(jsonPath("$[0].nome").value("Carla"))
                .andExpect(jsonPath("$[0].saldo").value(0))
                .andExpect(jsonPath("$[0].desde").doesNotExist())
                .andExpect(jsonPath("$[0].ultimo_movimento").value("2026-11-28T12:00:00Z"))
                .andExpect(jsonPath("$[1].nome").value("Maria"))
                .andExpect(jsonPath("$[1].saldo").value(2050))
                // o pagamento abateu o fiado mais antigo, mas ele ainda não foi todo pago: a dívida mais velha é de 1/11
                .andExpect(jsonPath("$[1].desde").value("2026-11-01T12:00:00Z"));
    }
}
