package br.com.caderneta.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Acumula erros de validação por campo e lança um único ErroApi (400).
 *
 * Dois formatos, como no DRF:
 *  - erro(campo, msg): lista de mensagens {"campo": ["msg"]} (erros de serializer);
 *  - erroTexto(campo, msg): texto simples {"campo": "msg"} (erros levantados nas views).
 */
public final class Validador {

    private final Map<String, Object> erros = new LinkedHashMap<>();

    @SuppressWarnings("unchecked")
    public Validador erro(String campo, String mensagem) {
        ((List<String>) erros.computeIfAbsent(campo, k -> new ArrayList<String>())).add(mensagem);
        return this;
    }

    public Validador erroTexto(String campo, String mensagem) {
        erros.put(campo, mensagem);
        return this;
    }

    public boolean temErros() {
        return !erros.isEmpty();
    }

    /** Os erros acumulados, no formato de "detalhes" da resposta. */
    public Map<String, Object> erros() {
        return erros;
    }

    public boolean temErro(String campo) {
        return erros.containsKey(campo);
    }

    public void lancarSeHouverErros() {
        if (!erros.isEmpty()) {
            throw ErroApi.validacao(erros);
        }
    }
}
