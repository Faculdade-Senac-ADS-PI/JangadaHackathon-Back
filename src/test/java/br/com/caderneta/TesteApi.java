package br.com.caderneta;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import br.com.caderneta.core.LimitadorTaxa;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Base dos testes de API: sobe a aplicação inteira com Postgres real (Testcontainers)
 * e chama os endpoints com MockMvc. Cada teste roda numa transação que é desfeita no
 * fim, então os cenários não interferem uns nos outros.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
public abstract class TesteApi {

    protected static final String PIN = "4821";

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper json;
    @Autowired
    protected LimitadorTaxa limitador;
    @Autowired
    protected JdbcTemplate jdbc;

    /** Uma loja logada: código, token de acesso e refresh. */
    public record Sessao(String codigo, String access, String refresh) {
    }

    /** O limite de requisições é por IP: sem zerar, os testes se bloqueariam entre si. */
    @BeforeEach
    void zerarLimites() {
        limitador.limpar();
    }

    protected MockHttpServletRequestBuilder comJson(MockHttpServletRequestBuilder requisicao, Object corpo) {
        return requisicao.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corpo));
    }

    protected ResultActions postJson(String url, Object corpo) throws Exception {
        return mvc.perform(comJson(post(url), corpo));
    }

    protected ResultActions postJson(String url, Object corpo, Sessao como) throws Exception {
        return mvc.perform(comJson(post(url), corpo).header("Authorization", "Bearer " + como.access()));
    }

    protected ResultActions putJson(String url, Object corpo, Sessao como) throws Exception {
        return mvc.perform(comJson(put(url), corpo).header("Authorization", "Bearer " + como.access()));
    }

    protected ResultActions getComo(String url, Sessao como) throws Exception {
        return mvc.perform(get(url).header("Authorization", "Bearer " + como.access()));
    }

    protected ResultActions deleteComo(String url, Sessao como) throws Exception {
        return mvc.perform(delete(url).header("Authorization", "Bearer " + como.access()));
    }

    /** Cria uma loja pela API e devolve a sessão (código + tokens). */
    protected Sessao criarLoja() throws Exception {
        return criarLoja(PIN);
    }

    protected Sessao criarLoja(String pin) throws Exception {
        JsonNode corpo = ler(postJson("/api/v1/auth/lojas", mapa("pin", pin)));
        return new Sessao(corpo.get("codigo").asString(), corpo.get("access").asString(),
                corpo.get("refresh").asString());
    }

    /** Cria um cliente na loja e devolve o id. */
    protected String criarCliente(Sessao loja, String nome) throws Exception {
        return ler(postJson("/api/v1/clientes", mapa("nome", nome), loja)).get("id").asString();
    }

    /** Anota um lançamento e devolve o JSON da resposta. */
    protected JsonNode lancar(Sessao loja, String clienteId, String tipo, long valor, String data) throws Exception {
        Map<String, Object> corpo = mapa("tipo", tipo, "valor", valor, "data", data);
        if (clienteId != null) {
            corpo.put("cliente_id", clienteId);
        }
        return ler(postJson("/api/v1/lancamentos", corpo, loja));
    }

    protected JsonNode ler(ResultActions resultado) throws Exception {
        return json.readTree(resultado.andReturn().getResponse().getContentAsString());
    }

    protected static Map<String, Object> mapa(Object... paresChaveValor) {
        Map<String, Object> mapa = new java.util.LinkedHashMap<>();
        for (int i = 0; i < paresChaveValor.length; i += 2) {
            mapa.put((String) paresChaveValor[i], paresChaveValor[i + 1]);
        }
        return mapa;
    }
}
