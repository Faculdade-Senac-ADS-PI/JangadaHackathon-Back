package br.com.caderneta.produtos;

import java.util.List;

/** Resultado da importação: quantos entraram, quantos só mudaram de preço e a tabela completa. */
public record ImportacaoResponse(int criados, int atualizados, List<ProdutoResponse> produtos) {
}
