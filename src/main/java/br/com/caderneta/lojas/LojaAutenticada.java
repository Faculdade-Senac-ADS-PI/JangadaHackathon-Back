package br.com.caderneta.lojas;

import java.util.List;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Autenticação de uma requisição com token válido. O "principal" é a própria Loja,
 * então os controllers recebem a loja logada com @AuthenticationPrincipal Loja.
 */
public class LojaAutenticada extends AbstractAuthenticationToken {

    private final transient Loja loja;

    public LojaAutenticada(Loja loja) {
        super(List.of(new SimpleGrantedAuthority("ROLE_LOJA")));
        this.loja = loja;
        setAuthenticated(true);
    }

    @Override
    public Object getCredentials() {
        return null;
    }

    @Override
    public Object getPrincipal() {
        return loja;
    }
}
