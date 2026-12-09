package br.com.caderneta.lojas;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Refresh token que já foi usado. Como o refresh gira a cada renovação (rotação),
 * o token antigo vai para esta lista e não pode ser usado de novo.
 */
@Entity
@Table(name = "tokens_revogados")
public class TokenRevogado {

    @Id
    @Column(length = 64)
    private String jti;

    @Column(nullable = false)
    private Instant expiraEm;

    @Column(nullable = false)
    private Instant revogadoEm = Instant.now();

    protected TokenRevogado() {
    }

    public TokenRevogado(String jti, Instant expiraEm) {
        this.jti = jti;
        this.expiraEm = expiraEm;
    }

    public String getJti() {
        return jti;
    }

    public Instant getExpiraEm() {
        return expiraEm;
    }
}
