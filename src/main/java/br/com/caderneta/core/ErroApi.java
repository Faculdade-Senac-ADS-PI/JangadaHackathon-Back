package br.com.caderneta.core;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Erro de negócio que vira uma resposta JSON padronizada:
 * {"erro": true, "status_code": N, "mensagem": "...", "detalhes": {...}}
 *
 * Lançado pelas regras de negócio e convertido em resposta pelo ErroHandler.
 */
public class ErroApi extends RuntimeException {

    private final int status;
    private final transient Object detalhes;

    public ErroApi(int status, String mensagem, Object detalhes) {
        // sem stack trace: são erros esperados, não falhas do programa
        super(mensagem, null, false, false);
        this.status = status;
        this.detalhes = detalhes;
    }

    public int getStatus() {
        return status;
    }

    public Object getDetalhes() {
        return detalhes;
    }

    /** Erro de validação de campos: 400 com "detalhes" por campo. */
    public static ErroApi validacao(Map<String, Object> detalhes) {
        return new ErroApi(400, "Erro de validacao", detalhes);
    }

    /** 400 com uma mensagem simples (sem detalhes por campo). */
    public static ErroApi requisicaoInvalida(String mensagem) {
        return new ErroApi(400, mensagem, null);
    }

    public static ErroApi naoAutenticado(String mensagem) {
        return new ErroApi(401, mensagem, null);
    }

    public static ErroApi proibido(String mensagem) {
        return new ErroApi(403, mensagem, null);
    }

    /** 404 para objeto inexistente (ou que pertence a outra loja): sem campo "mensagem". */
    public static ErroApi naoEncontrado() {
        return new ErroApi(404, null, null);
    }

    /** 409: a operação conflita com o estado atual (ex.: código já usado). */
    public static ErroApi conflito(String mensagem) {
        return new ErroApi(409, mensagem, null);
    }

    /** 429: passou do limite de tentativas. */
    public static ErroApi muitasRequisicoes(long esperarSegundos) {
        return new ErroApi(429, "Muitas tentativas. Espere " + esperarSegundos + " segundos e tente de novo.", null);
    }

    /** Token inválido ao renovar: 401 com {"detail": "...", "code": "token_not_valid"} em "detalhes". */
    public static ErroApi tokenInvalido(String detalhe) {
        Map<String, Object> detalhes = new LinkedHashMap<>();
        detalhes.put("detail", detalhe);
        detalhes.put("code", "token_not_valid");
        return new ErroApi(401, "Erro de validacao", detalhes);
    }
}
