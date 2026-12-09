package br.com.caderneta.core;

import java.time.Clock;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import br.com.caderneta.lojas.JwtParaLoja;
import br.com.caderneta.lojas.JwtService;
import tools.jackson.databind.ObjectMapper;

/**
 * Segurança da API: autenticação por JWT (Bearer), sem sessão, com CORS e cabeçalhos de segurança.
 *
 * Rotas públicas: criar loja, login, renovar token, health e a documentação (quando aberta).
 * Todo o resto exige token, e o token identifica a loja: cada loja só enxerga os próprios dados.
 */
@Configuration
public class SecurityConfig {

    /** Nestas rotas o Authorization é ignorado (um token vencido no navegador não pode bloquear o login). */
    private static final Set<String> SEM_TOKEN = Set.of(
            "/api/v1/auth/lojas", "/api/v1/auth/login", "/api/v1/auth/refresh");

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @ConditionalOnMissingBean
    Clock relogio() {
        return Clock.systemUTC();
    }

    /** Fuso em que o comerciante vive: define o que é "hoje" e o fechamento do mês. */
    @Bean
    ZoneId fuso(CadernetaProperties props) {
        return ZoneId.of(props.fuso());
    }

    @Bean
    SecurityFilterChain filtros(HttpSecurity http, JwtService jwt, JwtParaLoja conversor,
            ErrosSeguranca erros, LimitadorTaxa limitador, CadernetaProperties props, ObjectMapper mapper)
            throws Exception {

        BearerTokenResolver padrao = new DefaultBearerTokenResolver();
        BearerTokenResolver resolver = request ->
                SEM_TOKEN.contains(request.getRequestURI()) ? null : padrao.resolve(request);

        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(h -> h
                        .frameOptions(f -> f.deny())
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN))
                        .httpStrictTransportSecurity(s -> s
                                .includeSubDomains(true)
                                .preload(true)
                                .maxAgeInSeconds(31536000)))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(erros)
                        .accessDeniedHandler(erros))
                .oauth2ResourceServer(o -> o
                        .bearerTokenResolver(resolver)
                        .authenticationEntryPoint(erros)
                        .accessDeniedHandler(erros)
                        .jwt(j -> j
                                .decoder(jwt.decodificadorDeAcesso())
                                .jwtAuthenticationConverter(conversor)))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/v1/health/").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/lojas", "/api/v1/auth/login",
                                "/api/v1/auth/refresh").permitAll()
                        .requestMatchers("/api/docs/**", "/api/schema/**",
                                "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated())
                // O limite de requisições roda depois da leitura do token, para saber quem é a loja.
                .addFilterAfter(new FiltroLimiteRequisicoes(limitador, props, mapper),
                        BearerTokenAuthenticationFilter.class);
        return http.build();
    }

    /** CORS: só o frontend (origens em CORS_ALLOWED_ORIGINS) pode chamar a API pelo navegador. */
    @Bean
    CorsConfigurationSource corsConfigurationSource(CadernetaProperties props) {
        CorsConfiguration cors = new CorsConfiguration();
        if (props.corsLiberarTudo()) {
            cors.setAllowedOriginPatterns(List.of("*"));
        } else {
            cors.setAllowedOrigins(Arrays.stream(props.corsAllowedOrigins().split(","))
                    .map(String::trim)
                    .filter(o -> !o.isEmpty())
                    .toList());
        }
        cors.setAllowedMethods(List.of("DELETE", "GET", "OPTIONS", "PATCH", "POST", "PUT"));
        cors.setAllowedHeaders(List.of("*"));
        cors.setAllowCredentials(false);
        cors.setMaxAge(86400L);

        UrlBasedCorsConfigurationSource fonte = new UrlBasedCorsConfigurationSource();
        fonte.registerCorsConfiguration("/**", cors);
        return fonte;
    }
}
