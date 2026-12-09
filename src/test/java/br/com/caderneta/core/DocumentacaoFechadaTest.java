package br.com.caderneta.core;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import br.com.caderneta.TesteApi;

/** Com API_DOCS_PUBLICAS=false (o padrão em produção) a documentação não existe. */
@TestPropertySource(properties = "caderneta.api-docs-publicas=false")
class DocumentacaoFechadaTest extends TesteApi {

    @Test
    void documentacaoFechadaResponde404() throws Exception {
        mvc.perform(get("/api/schema/")).andExpect(status().isNotFound());
        mvc.perform(get("/api/docs/")).andExpect(status().isNotFound());
        mvc.perform(get("/api/docs/swagger-ui/index.html")).andExpect(status().isNotFound());
    }

    @Test
    void aApiContinuaFuncionando() throws Exception {
        mvc.perform(get("/api/v1/health/")).andExpect(status().isOk());
    }
}
