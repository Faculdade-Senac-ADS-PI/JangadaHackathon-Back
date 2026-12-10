package br.com.caderneta.lojas;

import org.springframework.security.core.AuthenticationException;

/** Token válido, mas a loja dele não pode mais acessar (não existe ou foi desativada). */
public class CredenciaisException extends AuthenticationException {

    private final String detalhe;
    private final String codigo;

    public CredenciaisException(String detalhe, String codigo) {
        super(detalhe);
        this.detalhe = detalhe;
        this.codigo = codigo;
    }

    public String getDetalhe() {
        return detalhe;
    }

    public String getCodigo() {
        return codigo;
    }
}
