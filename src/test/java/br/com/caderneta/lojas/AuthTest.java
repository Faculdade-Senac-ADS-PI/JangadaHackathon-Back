package br.com.caderneta.lojas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import br.com.caderneta.TesteApi;
import tools.jackson.databind.JsonNode;

/** Criar loja, login com código + PIN, tokens e rate limit. */
class AuthTest extends TesteApi {

    private static final String LOJAS = "/api/v1/auth/lojas";
    private static final String LOGIN = "/api/v1/auth/login";
    private static final String REFRESH = "/api/v1/auth/refresh";

    @org.springframework.beans.factory.annotation.Autowired
    jakarta.persistence.EntityManager em;

    private ResultActions logar(String codigo, String pin) throws Exception {
        return postJson(LOGIN, mapa("codigo", codigo, "pin", pin));
    }

    @Test
    void criarLojaDevolveCodigoETokens() throws Exception {
        postJson(LOJAS, mapa("pin", "1234", "nome", "Mercearia da Ana", "pix", "ana@pix.com"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(org.hamcrest.Matchers.matchesRegex("[A-HJKMNP-Z2-9]{6}")))
                .andExpect(jsonPath("$.nome").value("Mercearia da Ana"))
                .andExpect(jsonPath("$.pix").value("ana@pix.com"))
                .andExpect(jsonPath("$.access").isNotEmpty())
                .andExpect(jsonPath("$.refresh").isNotEmpty())
                .andExpect(jsonPath("$.pin").doesNotExist())
                .andExpect(jsonPath("$.pin_hash").doesNotExist());
    }

    @Test
    void oPinFicaGuardadoComBcrypt() throws Exception {
        Sessao loja = criarLoja("1234");
        String hash = jdbc.queryForObject("select pin_hash from lojas where codigo = ?", String.class, loja.codigo());
        assertThat(hash).startsWith("$2").doesNotContain("1234");
    }

    @Test
    void cadaLojaRecebeUmCodigoDiferente() throws Exception {
        assertThat(criarLoja().codigo()).isNotEqualTo(criarLoja().codigo());
    }

    @Test
    void pinPrecisaTerDe4A6Numeros() throws Exception {
        for (String ruim : new String[] {"123", "1234567", "abcd", "12 34", ""}) {
            postJson(LOJAS, mapa("pin", ruim))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.erro").value(true))
                    .andExpect(jsonPath("$.status_code").value(400))
                    .andExpect(jsonPath("$.mensagem").value("Erro de validacao"))
                    .andExpect(jsonPath("$.detalhes.pin[0]").value("O PIN deve ter de 4 a 6 números."));
        }
        postJson(LOJAS, mapa("nome", "sem pin")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.pin[0]").value("Este campo é obrigatório."));
        postJson(LOJAS, mapa("pin", "123456")).andExpect(status().isCreated());
        postJson(LOJAS, mapa("pin", 1234)).andExpect(status().isCreated()); // número também vale
    }

    @Test
    void nomeEPixTemLimiteDeTamanho() throws Exception {
        postJson(LOJAS, mapa("pin", "1234", "nome", "x".repeat(61), "pix", "y".repeat(81)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.nome").exists())
                .andExpect(jsonPath("$.detalhes.pix").exists());
    }

    @Test
    void loginComCodigoEPinCorretos() throws Exception {
        Sessao loja = criarLoja("4321");

        logar(loja.codigo(), "4321")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(loja.codigo()))
                .andExpect(jsonPath("$.access").isNotEmpty())
                .andExpect(jsonPath("$.refresh").isNotEmpty());
        // o código vale em minúsculas e com espaços nas pontas
        logar(" " + loja.codigo().toLowerCase() + " ", "4321").andExpect(status().isOk());
    }

    @Test
    void loginComPinErradoOuCodigoInexistenteDaMesmaResposta() throws Exception {
        Sessao loja = criarLoja("4321");

        String errado = logar(loja.codigo(), "0000").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value(true))
                .andExpect(jsonPath("$.status_code").value(401))
                .andReturn().getResponse().getContentAsString();
        String inexistente = logar("AAAAAA", "4321").andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String malFormado = logar("x", "4321").andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(inexistente).isEqualTo(errado);
        assertThat(malFormado).isEqualTo(errado);
        assertThat(errado).contains("Código ou PIN incorretos.");
    }

    @Test
    void loginSemCamposObrigatoriosEhErroDeValidacao() throws Exception {
        postJson(LOGIN, mapa("pin", "1234")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.codigo").exists());
    }

    @Test
    void tokenDeAcessoAbreAsRotasProtegidas() throws Exception {
        Sessao loja = criarLoja();

        getComo("/api/v1/loja", loja).andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(loja.codigo()));
        mvc.perform(get("/api/v1/loja")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value(true));
        mvc.perform(get("/api/v1/loja").header("Authorization", "Bearer lixo"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detalhes.code").value("token_not_valid"));
    }

    @Test
    void refreshTokenNaoServeComoAcesso() throws Exception {
        Sessao loja = criarLoja();
        mvc.perform(get("/api/v1/loja").header("Authorization", "Bearer " + loja.refresh()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenVencidoNoNavegadorNaoBloqueiaOLogin() throws Exception {
        Sessao loja = criarLoja();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(LOGIN)
                        .header("Authorization", "Bearer token-velho")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(mapa("codigo", loja.codigo(), "pin", PIN))))
                .andExpect(status().isOk());
    }

    @Test
    void refreshTrocaOsTokensEOAntigoNaoVale() throws Exception {
        Sessao loja = criarLoja();

        JsonNode novos = ler(postJson(REFRESH, mapa("refresh", loja.refresh())).andExpect(status().isOk())
                .andExpect(jsonPath("$.access").isNotEmpty()).andExpect(jsonPath("$.refresh").isNotEmpty()));
        assertThat(novos.get("refresh").asString()).isNotEqualTo(loja.refresh());
        getComo("/api/v1/loja", new Sessao(loja.codigo(), novos.get("access").asString(), "")).andExpect(status().isOk());

        // reusar o refresh antigo é recusado (rotação com blacklist)
        postJson(REFRESH, mapa("refresh", loja.refresh())).andExpect(status().isUnauthorized());
        // o novo refresh continua valendo
        postJson(REFRESH, mapa("refresh", novos.get("refresh").asString())).andExpect(status().isOk());
    }

    @Test
    void refreshRecusaAccessTokenELixo() throws Exception {
        Sessao loja = criarLoja();
        postJson(REFRESH, mapa("refresh", loja.access())).andExpect(status().isUnauthorized());
        postJson(REFRESH, mapa("refresh", "lixo")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detalhes.code").value("token_not_valid"));
        postJson(REFRESH, mapa()).andExpect(status().isBadRequest());
    }

    @Test
    void loginTemLimiteDeTentativasPorIp() throws Exception {
        Sessao loja = criarLoja();
        for (int i = 0; i < 5; i++) {
            logar(loja.codigo(), "0000").andExpect(status().isUnauthorized());
        }
        logar(loja.codigo(), PIN).andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.erro").value(true))
                .andExpect(jsonPath("$.status_code").value(429));
    }

    @Test
    void lojaDesativadaPerdeOAcessoNaHora() throws Exception {
        Sessao loja = criarLoja();
        jdbc.update("update lojas set ativa = false where codigo = ?", loja.codigo());
        em.clear(); // o UPDATE foi direto no banco: esquece a loja que o Hibernate já tinha em memória

        getComo("/api/v1/loja", loja).andExpect(status().isUnauthorized());
        logar(loja.codigo(), PIN).andExpect(status().isUnauthorized());
    }
}
