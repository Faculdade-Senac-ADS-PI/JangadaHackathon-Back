package br.com.caderneta.lojas;

import java.time.Instant;

/** Dados da loja logada (nunca inclui o PIN). */
public record LojaResponse(String codigo, String nome, String pix, Instant criadoEm) {

    static LojaResponse de(Loja loja) {
        return new LojaResponse(loja.getCodigo(), loja.getNome(), loja.getPix(), loja.getCriadoEm());
    }
}
