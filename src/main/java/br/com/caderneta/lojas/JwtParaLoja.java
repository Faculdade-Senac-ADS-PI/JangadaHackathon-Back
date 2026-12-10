package br.com.caderneta.lojas;

import java.util.UUID;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/** Transforma um JWT válido na Loja autenticada. Se a loja foi desativada, o token deixa de valer na hora. */
@Component
public class JwtParaLoja implements Converter<Jwt, AbstractAuthenticationToken> {

    private final LojaRepository lojas;

    public JwtParaLoja(LojaRepository lojas) {
        this.lojas = lojas;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        UUID id;
        try {
            id = UUID.fromString(jwt.getClaimAsString("loja_id"));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new CredenciaisException("O token não identifica nenhuma loja", "token_not_valid");
        }
        Loja loja = lojas.findById(id)
                .orElseThrow(() -> new CredenciaisException("Loja não encontrada", "loja_not_found"));
        if (!loja.isAtiva()) {
            throw new CredenciaisException("Loja está inativa", "loja_inactive");
        }
        return new LojaAutenticada(loja);
    }
}
