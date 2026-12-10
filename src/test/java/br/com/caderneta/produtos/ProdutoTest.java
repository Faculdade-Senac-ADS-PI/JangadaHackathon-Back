package br.com.caderneta.produtos;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;

import br.com.caderneta.TesteApi;

/** Tabela de preços: cadastro, variantes do mesmo produto, importação da planilha e isolamento entre lojas. */
class ProdutoTest extends TesteApi {

    private String criarProduto(Sessao loja, String nome, String variante, long preco) throws Exception {
        return ler(postJson("/api/v1/produtos", mapa("nome", nome, "variante", variante, "preco", preco), loja)
                .andExpect(status().isCreated())).get("id").asString();
    }

    @Test
    void criaListaEditaEApaga() throws Exception {
        Sessao loja = criarLoja();
        String id = ler(postJson("/api/v1/produtos", mapa("nome", " Arroz ", "variante", "5 kg", "preco", 2800), loja)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Arroz"))
                .andExpect(jsonPath("$.variante").value("5 kg"))
                .andExpect(jsonPath("$.preco").value(2800))).get("id").asString();
        criarProduto(loja, "arroz", "1 kg", 650); // outra variante do mesmo produto
        postJson("/api/v1/produtos", mapa("nome", "Bombom", "preco", 150), loja).andExpect(status().isCreated())
                .andExpect(jsonPath("$.variante").value(""));

        getComo("/api/v1/produtos", loja).andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].variante").value("1 kg"))
                .andExpect(jsonPath("$[1].variante").value("5 kg"))
                .andExpect(jsonPath("$[2].nome").value("Bombom"));

        putJson("/api/v1/produtos/" + id, mapa("preco", 2990), loja).andExpect(status().isOk())
                .andExpect(jsonPath("$.preco").value(2990))
                .andExpect(jsonPath("$.nome").value("Arroz")); // não enviado: fica como está

        deleteComo("/api/v1/produtos/" + id, loja).andExpect(status().isNoContent());
        getComo("/api/v1/produtos", loja).andExpect(jsonPath("$.length()").value(2));
        deleteComo("/api/v1/produtos/" + id, loja).andExpect(status().isNotFound());
    }

    @Test
    void naoDeixaRepetirOMesmoProdutoEVariante() throws Exception {
        Sessao loja = criarLoja();
        criarProduto(loja, "Leite", "1 L", 550);
        String outro = criarProduto(loja, "Leite", "", 500);
        postJson("/api/v1/produtos", mapa("nome", "LEITE", "variante", "1 l", "preco", 600), loja)
                .andExpect(status().isConflict());
        putJson("/api/v1/produtos/" + outro, mapa("variante", "1 L"), loja).andExpect(status().isConflict());
    }

    @Test
    void validaOsCampos() throws Exception {
        Sessao loja = criarLoja();
        postJson("/api/v1/produtos", mapa("variante", "1 kg", "preco", 100), loja).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.nome[0]").value("Este campo é obrigatório."));
        postJson("/api/v1/produtos", mapa("nome", "Arroz"), loja).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.preco").exists());
        postJson("/api/v1/produtos", mapa("nome", "Arroz", "preco", 0), loja).andExpect(status().isBadRequest());
        postJson("/api/v1/produtos", mapa("nome", "Arroz", "preco", 6.5), loja).andExpect(status().isBadRequest());
        postJson("/api/v1/produtos", mapa("nome", "x".repeat(61), "preco", 100), loja).andExpect(status().isBadRequest());
        postJson("/api/v1/produtos", mapa("nome", "Arroz", "variante", "x".repeat(31), "preco", 100), loja)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detalhes.variante").exists());
    }

    @Test
    void importaAPlanilhaCriandoNovosETrocandoPrecos() throws Exception {
        Sessao loja = criarLoja();
        criarProduto(loja, "Arroz", "1 kg", 600);

        postJson("/api/v1/produtos/importar", mapa("itens", List.of(
                mapa("nome", "arroz", "variante", "1 KG", "preco", 650),     // já existe: troca o preço
                mapa("nome", "Arroz", "variante", "5 kg", "preco", 2800),
                mapa("nome", "Café", "preco", 1290),
                mapa("nome", "Café", "preco", 1350))), loja)                  // repetido: vale o último
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.criados").value(2))
                .andExpect(jsonPath("$.atualizados").value(1))
                .andExpect(jsonPath("$.produtos.length()").value(3))
                .andExpect(jsonPath("$.produtos[0].variante").value("1 KG"))
                .andExpect(jsonPath("$.produtos[0].preco").value(650))
                .andExpect(jsonPath("$.produtos[2].preco").value(1350));
    }

    @Test
    void importacaoComErroNaoSalvaNadaEDizALinha() throws Exception {
        Sessao loja = criarLoja();
        postJson("/api/v1/produtos/importar", mapa("itens", List.of(
                mapa("nome", "Arroz", "preco", 650),
                mapa("nome", "", "preco", 100))), loja)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes['itens[1].nome']").exists());
        postJson("/api/v1/produtos/importar", mapa("itens", List.of()), loja).andExpect(status().isBadRequest());
        postJson("/api/v1/produtos/importar", mapa(), loja).andExpect(status().isBadRequest());
        getComo("/api/v1/produtos", loja).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void cadaLojaVeSoASuaTabela() throws Exception {
        Sessao minha = criarLoja();
        Sessao outra = criarLoja();
        String id = criarProduto(minha, "Arroz", "1 kg", 650);

        getComo("/api/v1/produtos", outra).andExpect(jsonPath("$.length()").value(0));
        putJson("/api/v1/produtos/" + id, mapa("preco", 1), outra).andExpect(status().isNotFound());
        deleteComo("/api/v1/produtos/" + id, outra).andExpect(status().isNotFound());
        criarProduto(outra, "Arroz", "1 kg", 700); // o mesmo nome em outra loja pode
        getComo("/api/v1/produtos", minha).andExpect(jsonPath("$[0].preco").value(650));
    }
}
