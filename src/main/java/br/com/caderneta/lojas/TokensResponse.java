package br.com.caderneta.lojas;

/** Par de tokens devolvido ao renovar. */
public record TokensResponse(String access, String refresh) {
}
