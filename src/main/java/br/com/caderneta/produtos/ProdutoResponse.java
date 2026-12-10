package br.com.caderneta.produtos;

import java.time.Instant;
import java.util.UUID;

/**
 * Produto da tabela de preços.
 *
 * @param variante tamanho, peso ou marca ("" quando o produto tem um preço só)
 * @param preco    em centavos
 */
public record ProdutoResponse(UUID id, String nome, String variante, long preco, Instant atualizadoEm) {

    static ProdutoResponse de(Produto p) {
        return new ProdutoResponse(p.getId(), p.getNome(), p.getVariante(), p.getPreco(), p.getAtualizadoEm());
    }
}
