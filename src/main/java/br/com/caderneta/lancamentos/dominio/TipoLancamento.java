package br.com.caderneta.lancamentos.dominio;

import java.util.Optional;

/**
 * FIADO: o cliente levou e ficou devendo. PAGAMENTO: o cliente pagou (abate o fiado mais antigo primeiro).
 * AVISTA: venda paga na hora, sem cliente.
 */
public enum TipoLancamento {
    FIADO("fiado"),
    PAGAMENTO("pagamento"),
    AVISTA("avista");

    private final String codigo;

    TipoLancamento(String codigo) {
        this.codigo = codigo;
    }

    /** Texto usado na API e no banco. */
    public String codigo() {
        return codigo;
    }

    public boolean exigeCliente() {
        return this != AVISTA;
    }

    public static Optional<TipoLancamento> de(String codigo) {
        for (TipoLancamento t : values()) {
            if (t.codigo.equals(codigo)) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }
}
