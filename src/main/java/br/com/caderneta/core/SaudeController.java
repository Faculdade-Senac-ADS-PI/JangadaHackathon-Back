package br.com.caderneta.core;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Verificação de saúde usada pela hospedagem (Railway) para saber se o servidor subiu.
 * Não consulta o banco, para responder rápido e não gastar conexões.
 */
@RestController
public class SaudeController {

    @GetMapping("/api/v1/health/")
    public Map<String, String> saude() {
        return Map.of("status", "ok");
    }
}
