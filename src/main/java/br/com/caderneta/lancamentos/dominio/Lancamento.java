package br.com.caderneta.lancamentos.dominio;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Um lançamento do caderno. Valor em CENTAVOS (inteiro).
 * clienteId é null só na venda à vista; fiado e pagamento sempre têm cliente.
 */
public record Lancamento(UUID id, UUID clienteId, TipoLancamento tipo, long valor, String descricao,
        Instant data, Instant criadoEm) {

    public static final long VALOR_MAXIMO = 100_000_000L; // R$ 1 milhão
    public static final int DESCRICAO_MAXIMA = 100;

    /** Cria um lançamento novo conferindo as regras. Junta todos os erros de campo numa só exceção. */
    public static Lancamento novo(UUID clienteId, String tipoTexto, Long valor, String descricao, Instant data,
            Instant agora) {
        Map<String, String> erros = new LinkedHashMap<>();

        TipoLancamento tipo = tipoTexto == null ? null : TipoLancamento.de(tipoTexto.strip()).orElse(null);
        if (tipo == null) {
            erros.put("tipo", "Use fiado, pagamento ou avista.");
        } else if (tipo.exigeCliente() && clienteId == null) {
            erros.put("cliente_id", "Escolha o cliente.");
        } else if (!tipo.exigeCliente() && clienteId != null) {
            erros.put("cliente_id", "Venda à vista não tem cliente.");
        }

        if (valor == null || valor <= 0) {
            erros.put("valor", "O valor precisa ser maior que zero.");
        } else if (valor > VALOR_MAXIMO) {
            erros.put("valor", "O valor passou do máximo de R$ 1.000.000,00.");
        }

        String texto = descricao == null ? "" : descricao.strip();
        if (texto.length() > DESCRICAO_MAXIMA) {
            erros.put("descricao", "Use no máximo " + DESCRICAO_MAXIMA + " caracteres.");
        }

        if (!erros.isEmpty()) {
            throw LancamentoExcecao.invalido(erros);
        }
        return new Lancamento(UUID.randomUUID(), clienteId, tipo, valor, texto, data == null ? agora : data, agora);
    }
}
