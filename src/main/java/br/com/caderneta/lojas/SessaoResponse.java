package br.com.caderneta.lojas;

/** Resposta de criar loja e de login: dados básicos da loja + os dois tokens. */
public record SessaoResponse(String codigo, String nome, String pix, String access, String refresh) {

    static SessaoResponse de(Loja loja, JwtService jwt) {
        return new SessaoResponse(loja.getCodigo(), loja.getNome(), loja.getPix(),
                jwt.novoAcesso(loja.getId()), jwt.novoRenovacao(loja.getId()));
    }
}
