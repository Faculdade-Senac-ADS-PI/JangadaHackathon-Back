package br.com.caderneta.core;

import java.io.IOException;

import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import br.com.caderneta.core.LimitadorTaxa.Resultado;
import br.com.caderneta.core.LimitadorTaxa.Taxa;
import br.com.caderneta.lojas.Loja;
import br.com.caderneta.lojas.LojaAutenticada;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.ObjectMapper;

/**
 * Limite de requisições (rate limit):
 *  - visitante anônimo: "anon" por IP; loja logada: "user" por loja;
 *  - mais um limite por escopo nas rotas sensíveis: login, cadastro de loja e renovação de token.
 * Quando passa do limite responde 429 com o cabeçalho Retry-After.
 */
public class FiltroLimiteRequisicoes extends OncePerRequestFilter {

    private final LimitadorTaxa limitador;
    private final ObjectMapper mapper;
    private final int numProxies;
    private final Taxa anon;
    private final Taxa user;
    private final Taxa login;
    private final Taxa registro;
    private final Taxa token;

    public FiltroLimiteRequisicoes(LimitadorTaxa limitador, CadernetaProperties props, ObjectMapper mapper) {
        this.limitador = limitador;
        this.mapper = mapper;
        CadernetaProperties.Limites l = props.limites();
        this.numProxies = l.numProxies();
        this.anon = Taxa.de(l.anon());
        this.user = Taxa.de(l.user());
        this.login = Taxa.de(l.login());
        this.registro = Taxa.de(l.registro());
        this.token = Taxa.de(l.token());
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String caminho = request.getRequestURI();
        // O health check da hospedagem não conta (e a pré-verificação do CORS também não).
        return !caminho.startsWith("/api/v1/")
                || caminho.equals("/api/v1/health/")
                || "OPTIONS".equals(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean logado = auth instanceof LojaAutenticada;
        String identidade = logado ? "l:" + ((Loja) auth.getPrincipal()).getId() : "ip:" + ip(request);

        Resultado geral = logado
                ? limitador.tentar("user_" + identidade, user)
                : limitador.tentar("anon_" + identidade, anon);
        if (!geral.permitido()) {
            bloquear(response, geral);
            return;
        }

        String escopo = escopoDa(request);
        if (escopo != null) {
            Taxa taxa = switch (escopo) {
                case "login" -> login;
                case "registro" -> registro;
                default -> token;
            };
            Resultado r = limitador.tentar(escopo + "_" + identidade, taxa);
            if (!r.permitido()) {
                bloquear(response, r);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private static String escopoDa(HttpServletRequest request) {
        if (!"POST".equals(request.getMethod())) {
            return null;
        }
        return switch (request.getRequestURI()) {
            case "/api/v1/auth/login" -> "login";
            case "/api/v1/auth/lojas" -> "registro";
            case "/api/v1/auth/refresh" -> "token";
            default -> null;
        };
    }

    /**
     * IP do cliente: com N proxies na frente, vale o N-ésimo endereço contado de trás para frente
     * no X-Forwarded-For (os anteriores podem ser forjados).
     */
    private String ip(HttpServletRequest request) {
        String encaminhado = request.getHeader("X-Forwarded-For");
        if (numProxies == 0 || encaminhado == null || encaminhado.isBlank()) {
            return request.getRemoteAddr();
        }
        String[] enderecos = encaminhado.split(",");
        return enderecos[enderecos.length - Math.min(numProxies, enderecos.length)].strip();
    }

    private void bloquear(HttpServletResponse response, Resultado r) throws IOException {
        response.setStatus(429);
        response.setHeader("Retry-After", String.valueOf(r.esperarSegundos()));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        mapper.writeValue(response.getWriter(), ErroHandler.corpo(429,
                "Muitas tentativas. Espere " + r.esperarSegundos() + " segundos e tente de novo.", null));
    }
}
