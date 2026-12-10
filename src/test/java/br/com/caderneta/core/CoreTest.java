package br.com.caderneta.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import br.com.caderneta.TesteApi;

/** Health, formato de erro, CORS, cabeçalhos de segurança, JSON em snake_case e Swagger. */
class CoreTest extends TesteApi {

    @Test
    void healthResponde() throws Exception {
        mvc.perform(get("/api/v1/health/")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void erroSegueOFormatoPadrao() throws Exception {
        // 401
        mvc.perform(get("/api/v1/clientes")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value(true)).andExpect(jsonPath("$.status_code").value(401))
                .andExpect(jsonPath("$.mensagem").isNotEmpty());
        // 404 de rota que não existe
        Sessao loja = criarLoja();
        getComo("/api/v1/nao-existe", loja).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value(true)).andExpect(jsonPath("$.status_code").value(404));
        // 405
        mvc.perform(post("/api/v1/relatorios/mes").header("Authorization", "Bearer " + loja.access()))
                .andExpect(status().isMethodNotAllowed()).andExpect(jsonPath("$.status_code").value(405));
        // 400 de validação traz "detalhes"
        postJson("/api/v1/clientes", mapa(), loja).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value(true)).andExpect(jsonPath("$.status_code").value(400))
                .andExpect(jsonPath("$.mensagem").value("Erro de validacao"))
                .andExpect(jsonPath("$.detalhes.nome").isArray());
    }

    @Test
    void jsonDeSaidaEmSnakeCase() throws Exception {
        Sessao loja = criarLoja();
        criarCliente(loja, "Maria");
        String corpo = getComo("/api/v1/clientes", loja).andReturn().getResponse().getContentAsString();
        assertThat(corpo).contains("\"ultimo_movimento\"").contains("\"criado_em\"").doesNotContain("ultimoMovimento");
    }

    @Test
    void corsLiberaSoAsOrigensConfiguradas() throws Exception {
        mvc.perform(options("/api/v1/clientes")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(options("/api/v1/clientes")
                        .header("Origin", "https://site-do-mal.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void cabecalhosDeSeguranca() throws Exception {
        mvc.perform(get("/api/v1/health/").secure(true))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "same-origin"))
                .andExpect(header().string("Strict-Transport-Security", org.hamcrest.Matchers.containsString("max-age=31536000")));
    }

    @Test
    void esquemaOpenApiListaAsRotasDaApi() throws Exception {
        mvc.perform(get("/api/schema/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Caderneta API"))
                .andExpect(jsonPath("$.info.version").value(org.hamcrest.Matchers.matchesRegex("\\d+\\.\\d+\\.\\d+.*")))
                .andExpect(jsonPath("$.paths['/api/v1/auth/lojas']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/login']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/clientes']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/clientes/{id}/lancamentos']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/lancamentos']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/relatorios/mes']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/assistente/insights']").exists())
                .andExpect(jsonPath("$.components.securitySchemes.BearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.tags[*].name",
                        hasItems("auth", "loja", "clientes", "lancamentos", "relatorios", "assistente")));
    }

    @Test
    void swaggerUiEstaDisponivel() throws Exception {
        mvc.perform(get("/api/docs/")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/docs/swagger-ui/index.html")).andExpect(status().isOk());
    }
}
