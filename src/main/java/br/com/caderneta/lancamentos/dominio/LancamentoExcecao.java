package br.com.caderneta.lancamentos.dominio;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Violação de uma regra de negócio dos lançamentos. O domínio não conhece HTTP: quem chama
 * (a camada web) decide como transformar isto em resposta (404 ou 400).
 */
public class LancamentoExcecao extends RuntimeException {

    public enum Tipo {
        /** O lançamento ou o cliente não existe (ou é de outra loja). */
        NAO_ENCONTRADO,
        /** Dados que não respeitam as regras. */
        INVALIDO
    }

    private final Tipo tipo;
    private final transient Map<String, String> erros;

    private LancamentoExcecao(Tipo tipo, String mensagem, Map<String, String> erros) {
        super(mensagem, null, false, false); // erro esperado: sem stack trace
        this.tipo = tipo;
        this.erros = erros;
    }

    public static LancamentoExcecao naoEncontrado() {
        return new LancamentoExcecao(Tipo.NAO_ENCONTRADO, null, Map.of());
    }

    /** Erros por campo: {"valor": "mensagem"}. */
    public static LancamentoExcecao invalido(Map<String, String> erros) {
        return new LancamentoExcecao(Tipo.INVALIDO, "Erro de validacao", new LinkedHashMap<>(erros));
    }

    public static LancamentoExcecao invalido(String campo, String mensagem) {
        return invalido(Map.of(campo, mensagem));
    }

    public Tipo tipo() {
        return tipo;
    }

    public Map<String, String> erros() {
        return erros;
    }
}
