package br.com.caderneta.core;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configurações próprias da Caderneta (prefixo "caderneta" no application.yml).
 * Valores lidos do application.yml e de variáveis de ambiente.
 */
@ConfigurationProperties("caderneta")
public record CadernetaProperties(
        String secretKey,
        String corsAllowedOrigins,
        boolean corsLiberarTudo,
        boolean apiDocsPublicas,
        String fuso,
        Limites limites) {

    /** Limites de requisição no formato "5/min" ou "600/hour". */
    public record Limites(
            String anon,
            String user,
            String login,
            String registro,
            String token,
            String pinPorCodigo,
            int numProxies) {
    }
}
