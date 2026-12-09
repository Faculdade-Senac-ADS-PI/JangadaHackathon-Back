package br.com.caderneta.core;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import br.com.caderneta.lojas.CredenciaisException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.ObjectMapper;

/**
 * Respostas 401 e 403 geradas pelo Spring Security, no mesmo formato de erro da API.
 * O frontend só renova o token quando recebe 401, então token inválido ou expirado
 * nunca pode virar 403.
 */
@Component
public class ErrosSeguranca implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectMapper mapper;

    public ErrosSeguranca(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        Map<String, Object> corpo;
        if (e instanceof CredenciaisException c) {
            Map<String, Object> detalhes = new LinkedHashMap<>();
            detalhes.put("detail", c.getDetalhe());
            detalhes.put("code", c.getCodigo());
            corpo = ErroHandler.corpo(401, "Erro de validacao", detalhes);
        } else if (e instanceof OAuth2AuthenticationException) {
            // Token malformado, com assinatura errada, expirado ou do tipo errado.
            boolean expirado = e.getMessage() != null && e.getMessage().toLowerCase().contains("expired");
            Map<String, Object> mensagem = new LinkedHashMap<>();
            mensagem.put("token_class", "AccessToken");
            mensagem.put("token_type", "access");
            mensagem.put("message", expirado ? "Token expirado" : "O token é inválido");
            Map<String, Object> detalhes = new LinkedHashMap<>();
            detalhes.put("detail", "O token informado não é válido para qualquer tipo de token");
            detalhes.put("code", "token_not_valid");
            detalhes.put("messages", List.of(mensagem));
            corpo = ErroHandler.corpo(401, "Erro de validacao", detalhes);
        } else {
            corpo = ErroHandler.corpo(401, "As credenciais de autenticação não foram fornecidas.", null);
        }
        response.setHeader("WWW-Authenticate", "Bearer realm=\"api\"");
        escrever(response, 401, corpo);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
            throws IOException {
        escrever(response, 403, ErroHandler.corpo(403, "Você não tem permissão para executar essa ação.", null));
    }

    private void escrever(HttpServletResponse response, int status, Map<String, Object> corpo) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        mapper.writeValue(response.getWriter(), corpo);
    }
}
