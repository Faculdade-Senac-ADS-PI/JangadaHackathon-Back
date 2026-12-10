package br.com.caderneta.lojas;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import br.com.caderneta.TesteApi;

/** GET/PUT /loja: nome e chave Pix. */
class LojaTest extends TesteApi {

    @Test
    void verENomeEPixDaLoja() throws Exception {
        Sessao loja = criarLoja();

        getComo("/api/v1/loja", loja).andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(loja.codigo()))
                .andExpect(jsonPath("$.nome").value(""))
                .andExpect(jsonPath("$.pix").value(""))
                .andExpect(jsonPath("$.criado_em").isNotEmpty())
                .andExpect(jsonPath("$.pin_hash").doesNotExist());

        putJson("/api/v1/loja", mapa("nome", "  Mercearia Exemplo ", "pix", "11999990000"), loja)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Mercearia Exemplo"))
                .andExpect(jsonPath("$.pix").value("11999990000"));
        getComo("/api/v1/loja", loja).andExpect(jsonPath("$.nome").value("Mercearia Exemplo"));
    }

    @Test
    void campoNaoEnviadoFicaComoEstaEEnviadoVazioLimpa() throws Exception {
        Sessao loja = criarLoja();
        putJson("/api/v1/loja", mapa("nome", "Mercearia", "pix", "abc"), loja).andExpect(status().isOk());

        putJson("/api/v1/loja", mapa("nome", "Nova"), loja)
                .andExpect(jsonPath("$.nome").value("Nova")).andExpect(jsonPath("$.pix").value("abc"));
        putJson("/api/v1/loja", mapa("pix", ""), loja)
                .andExpect(jsonPath("$.nome").value("Nova")).andExpect(jsonPath("$.pix").value(""));
    }

    @Test
    void nomeEPixTemLimite() throws Exception {
        Sessao loja = criarLoja();
        putJson("/api/v1/loja", mapa("nome", "x".repeat(61)), loja).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.nome[0]").value("Use no máximo 60 caracteres."));
        putJson("/api/v1/loja", mapa("pix", "x".repeat(81)), loja).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.pix[0]").value("Use no máximo 80 caracteres."));
    }

    @Test
    void cadaLojaMudaSoOsPropriosDados() throws Exception {
        Sessao a = criarLoja();
        Sessao b = criarLoja();
        putJson("/api/v1/loja", mapa("nome", "Loja A"), a).andExpect(status().isOk());

        getComo("/api/v1/loja", b).andExpect(jsonPath("$.nome").value(""));
    }
}
