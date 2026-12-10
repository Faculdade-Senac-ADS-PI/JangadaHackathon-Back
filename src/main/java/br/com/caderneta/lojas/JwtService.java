package br.com.caderneta.lojas;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import br.com.caderneta.core.CadernetaProperties;

/**
 * Cria e lê os tokens JWT (HS256), com as mesmas regras do padrão JWT:
 * access vale 60 minutos, refresh vale 7 dias, e os claims são
 * token_type, loja_id, jti, iat e exp.
 */
@Service
public class JwtService {

    public static final Duration VALIDADE_ACESSO = Duration.ofMinutes(60);
    public static final Duration VALIDADE_RENOVACAO = Duration.ofDays(7);

    public static final String TIPO_ACESSO = "access";
    public static final String TIPO_RENOVACAO = "refresh";

    private final JwtEncoder codificador;
    private final NimbusJwtDecoder decodificadorGeral;
    private final NimbusJwtDecoder decodificadorAcesso;

    public JwtService(CadernetaProperties props) {
        byte[] bytes = props.secretKey().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException(
                    "SECRET_KEY ausente ou curta demais: ela assina os tokens de login (HS256) e precisa "
                            + "ter pelo menos 32 caracteres. Defina a variável de ambiente SECRET_KEY.");
        }
        SecretKey chave = new SecretKeySpec(bytes, "HmacSHA256");
        this.codificador = new NimbusJwtEncoder(new ImmutableSecret<>(chave));

        // Sem folga no relógio (sem tolerância), então o token expira na hora certa.
        OAuth2TokenValidator<Jwt> expiracao = new JwtTimestampValidator(Duration.ZERO);

        this.decodificadorGeral = NimbusJwtDecoder.withSecretKey(chave).macAlgorithm(MacAlgorithm.HS256).build();
        this.decodificadorGeral.setJwtValidator(expiracao);

        // Para acessar a API só vale o token de acesso: o refresh não pode ser usado como acesso.
        this.decodificadorAcesso = NimbusJwtDecoder.withSecretKey(chave).macAlgorithm(MacAlgorithm.HS256).build();
        this.decodificadorAcesso.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                expiracao,
                new JwtClaimValidator<String>("token_type", TIPO_ACESSO::equals)));
    }

    public String novoAcesso(UUID lojaId) {
        return criar(lojaId, TIPO_ACESSO, VALIDADE_ACESSO);
    }

    public String novoRenovacao(UUID lojaId) {
        return criar(lojaId, TIPO_RENOVACAO, VALIDADE_RENOVACAO);
    }

    private String criar(UUID lojaId, String tipo, Duration validade) {
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(agora)
                .expiresAt(agora.plus(validade))
                .id(UUID.randomUUID().toString().replace("-", ""))
                .claim("token_type", tipo)
                .claim("loja_id", lojaId.toString())
                .build();
        JwsHeader cabecalho = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        return codificador.encode(JwtEncoderParameters.from(cabecalho, claims)).getTokenValue();
    }

    /** Lê um token de qualquer tipo, conferindo assinatura e validade. Lança JwtException se inválido. */
    public Jwt decodificar(String token) throws JwtException {
        return decodificadorGeral.decode(token);
    }

    /** Decodificador usado pelo Spring Security para autenticar as requisições (só token de acesso). */
    public JwtDecoder decodificadorDeAcesso() {
        return decodificadorAcesso;
    }
}
