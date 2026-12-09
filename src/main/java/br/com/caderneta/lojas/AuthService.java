package br.com.caderneta.lojas;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.caderneta.core.CadernetaProperties;
import br.com.caderneta.core.Campos;
import br.com.caderneta.core.ErroApi;
import br.com.caderneta.core.LimitadorTaxa;
import br.com.caderneta.core.LimitadorTaxa.Resultado;
import br.com.caderneta.core.LimitadorTaxa.Taxa;
import br.com.caderneta.core.Validador;

/** Criar loja, login com código + PIN e renovação de tokens. */
@Service
public class AuthService {

    static final String CREDENCIAIS_INVALIDAS = "Código ou PIN incorretos.";
    /** Sem 0, O, 1, I, L: letras e números que se confundem. */
    static final String ALFABETO = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    static final Pattern FORMATO_CODIGO = Pattern.compile("^[A-HJKMNP-Z2-9]{6}$");
    private static final Pattern FORMATO_PIN = Pattern.compile("^\\d{4,6}$");

    private final LojaRepository lojas;
    private final TokenRevogadoRepository revogados;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final LimitadorTaxa limitador;
    private final Taxa pinPorCodigo;
    private final SecureRandom aleatorio = new SecureRandom();

    /** Hash de mentira, usado para gastar o mesmo tempo quando o código não existe. */
    private final String hashFalso;

    public AuthService(LojaRepository lojas, TokenRevogadoRepository revogados, PasswordEncoder encoder,
            JwtService jwt, LimitadorTaxa limitador, CadernetaProperties props) {
        this.lojas = lojas;
        this.revogados = revogados;
        this.encoder = encoder;
        this.jwt = jwt;
        this.limitador = limitador;
        this.pinPorCodigo = Taxa.de(props.limites().pinPorCodigo());
        this.hashFalso = encoder.encode("pin-falso-para-igualar-o-tempo");
    }

    /** Cria a loja com um código novo e o PIN escolhido. Já devolve os tokens (a loja entra logada). */
    @Transactional
    public SessaoResponse criarLoja(Map<String, Object> corpo) {
        Validador v = new Validador();
        String pin = lerPin(v, corpo.get("pin"));
        String nome = Campos.texto(v, "nome", corpo.get("nome"), 60, false);
        String pix = Campos.texto(v, "pix", corpo.get("pix"), 80, false);
        v.lancarSeHouverErros();

        Loja loja = lojas.saveAndFlush(new Loja(novoCodigo(), encoder.encode(pin), nome, pix));
        return SessaoResponse.de(loja, jwt);
    }

    public SessaoResponse login(Map<String, Object> corpo) {
        Validador v = new Validador();
        String codigo = Campos.texto(v, "codigo", corpo.get("codigo"), 20, true);
        String pin = Campos.texto(v, "pin", corpo.get("pin"), 20, true);
        v.lancarSeHouverErros();
        codigo = codigo.toUpperCase();

        // Trava tentativas de PIN contra o mesmo código, venham de onde vierem (PIN de 4 dígitos tem só 10 mil opções).
        Resultado r = limitador.tentar("pin_" + codigo, pinPorCodigo);
        if (!r.permitido()) {
            throw ErroApi.muitasRequisicoes(r.esperarSegundos());
        }

        Loja loja = FORMATO_CODIGO.matcher(codigo).matches() ? lojas.findByCodigo(codigo).orElse(null) : null;
        if (loja == null) {
            encoder.matches(pin, hashFalso);
            throw ErroApi.naoAutenticado(CREDENCIAIS_INVALIDAS);
        }
        if (!encoder.matches(pin, loja.getPinHash()) || !loja.isAtiva()) {
            throw ErroApi.naoAutenticado(CREDENCIAIS_INVALIDAS);
        }
        return SessaoResponse.de(loja, jwt);
    }

    /**
     * Troca um refresh token por um novo par de tokens. O refresh usado vai para a lista
     * de revogados: reutilizá-lo depois dá erro (rotação com blacklist).
     */
    @Transactional
    public TokensResponse renovar(Map<String, Object> corpo) {
        Validador v = new Validador();
        String token = Campos.texto(v, "refresh", corpo.get("refresh"), 0, true);
        v.lancarSeHouverErros();

        Jwt lido = lerToken(token);
        if (!JwtService.TIPO_RENOVACAO.equals(lido.getClaimAsString("token_type"))) {
            throw ErroApi.tokenInvalido("Token tem tipo errado");
        }
        String jti = lido.getId();
        if (revogados.existsById(jti)) {
            throw ErroApi.tokenInvalido("Token está na blacklist");
        }
        UUID id = idDaLoja(lido);
        Loja loja = id == null ? null : lojas.findById(id).orElse(null);
        if (loja == null || !loja.isAtiva()) {
            throw ErroApi.naoAutenticado("Nenhuma loja ativa encontrada para o token fornecido.");
        }

        revogados.apagarExpirados(Instant.now());
        revogados.save(new TokenRevogado(jti, lido.getExpiresAt()));
        return new TokensResponse(jwt.novoAcesso(id), jwt.novoRenovacao(id));
    }

    private String novoCodigo() {
        for (int tentativa = 0; tentativa < 20; tentativa++) {
            StringBuilder sb = new StringBuilder(6);
            for (int i = 0; i < 6; i++) {
                sb.append(ALFABETO.charAt(aleatorio.nextInt(ALFABETO.length())));
            }
            String codigo = sb.toString();
            if (!lojas.existsByCodigo(codigo)) {
                return codigo;
            }
        }
        throw new IllegalStateException("Não foi possível gerar um código de loja");
    }

    private Jwt lerToken(String token) {
        try {
            return jwt.decodificar(token);
        } catch (JwtException e) {
            boolean expirado = e.getMessage() != null && e.getMessage().toLowerCase().contains("expired");
            throw ErroApi.tokenInvalido(expirado ? "Token está expirado" : "O token é inválido");
        }
    }

    private static UUID idDaLoja(Jwt lido) {
        try {
            return UUID.fromString(lido.getClaimAsString("loja_id"));
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;
        }
    }

    private static String lerPin(Validador v, Object bruto) {
        if (bruto == null) {
            v.erro("pin", Campos.OBRIGATORIO);
            return null;
        }
        String pin = bruto.toString().strip();
        if (!FORMATO_PIN.matcher(pin).matches()) {
            v.erro("pin", "O PIN deve ter de 4 a 6 números.");
            return null;
        }
        return pin;
    }
}
