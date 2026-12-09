package br.com.caderneta.core;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.UUID;

/**
 * Leitura e validação de campos vindos do JSON, com mensagens simples em português.
 * Cada método devolve o valor já limpo, ou null quando o campo é inválido
 * (o erro fica registrado no Validador).
 */
public final class Campos {

    public static final String OBRIGATORIO = "Este campo é obrigatório.";
    public static final String NULO = "Este campo não pode ser nulo.";
    public static final String EM_BRANCO = "Este campo não pode ser em branco.";

    private Campos() {
    }

    public static String maximoCaracteres(int max) {
        return "Use no máximo " + max + " caracteres.";
    }

    /** Texto com espaços das pontas removidos. Campo ausente (null) vira "" quando opcional. */
    public static String texto(Validador v, String campo, Object bruto, int max, boolean obrigatorio) {
        if (bruto == null) {
            if (obrigatorio) {
                v.erro(campo, OBRIGATORIO);
                return null;
            }
            return "";
        }
        if (!(bruto instanceof String) && !(bruto instanceof Number)) {
            v.erro(campo, "Não é um texto válido.");
            return null;
        }
        String texto = bruto.toString().strip();
        if (texto.isEmpty() && obrigatorio) {
            v.erro(campo, EM_BRANCO);
            return null;
        }
        if (max > 0 && texto.length() > max) {
            v.erro(campo, maximoCaracteres(max));
            return null;
        }
        return texto;
    }

    /** Número inteiro (JSON number sem casas decimais, ou texto numérico). Null + erro se inválido. */
    public static Long inteiro(Validador v, String campo, Object bruto) {
        if (bruto == null) {
            v.erro(campo, OBRIGATORIO);
            return null;
        }
        if (bruto instanceof Integer || bruto instanceof Long || bruto instanceof Short) {
            return ((Number) bruto).longValue();
        }
        if (bruto instanceof String s) {
            try {
                return Long.valueOf(s.strip());
            } catch (NumberFormatException e) {
                // cai na mensagem abaixo
            }
        }
        v.erro(campo, "Informe um número inteiro.");
        return null;
    }

    public static UUID uuid(Validador v, String campo, Object bruto) {
        if (bruto == null) {
            v.erro(campo, OBRIGATORIO);
            return null;
        }
        try {
            return UUID.fromString(bruto.toString().strip());
        } catch (IllegalArgumentException e) {
            v.erro(campo, "Identificador inválido.");
            return null;
        }
    }

    /** Data e hora no formato ISO-8601 (ex.: 2026-12-07T15:30:00Z ou com fuso -03:00). Ausente = null sem erro. */
    public static Instant instante(Validador v, String campo, Object bruto) {
        if (bruto == null) {
            return null;
        }
        try {
            String texto = bruto.toString().strip();
            return texto.endsWith("Z") ? Instant.parse(texto) : OffsetDateTime.parse(texto).toInstant();
        } catch (DateTimeParseException e) {
            v.erro(campo, "Data inválida. Use o formato 2026-12-07T15:30:00Z.");
            return null;
        }
    }
}
