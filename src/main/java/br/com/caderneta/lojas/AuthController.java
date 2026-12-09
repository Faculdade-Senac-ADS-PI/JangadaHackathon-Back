package br.com.caderneta.lojas;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.tags.Tag;

/** Criar loja, login e renovar token (rotas /api/v1/auth/...). */
@Tag(name = "auth", description = "Criar loja, login e renovar token")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    /** Cria a loja: {"pin": "1234", "nome": "opcional", "pix": "opcional"}. Devolve o código e os tokens. */
    @PostMapping("/lojas")
    public ResponseEntity<SessaoResponse> criarLoja(@RequestBody Map<String, Object> corpo) {
        return ResponseEntity.status(HttpStatus.CREATED).body(auth.criarLoja(corpo));
    }

    /** Login: {"codigo": "K7M2PQ", "pin": "1234"}. */
    @PostMapping("/login")
    public SessaoResponse login(@RequestBody Map<String, Object> corpo) {
        return auth.login(corpo);
    }

    /** Troca um refresh token por um novo par de tokens (o refresh antigo deixa de valer). */
    @PostMapping("/refresh")
    public TokensResponse renovar(@RequestBody Map<String, Object> corpo) {
        return auth.renovar(corpo);
    }
}
