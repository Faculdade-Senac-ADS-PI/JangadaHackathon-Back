package br.com.caderneta.relatorios.dominio;

import java.util.Collection;

import br.com.caderneta.lancamentos.dominio.Lancamento;

/**
 * Soma de lançamentos por tipo, em centavos.
 *
 * @param avista   vendas pagas na hora
 * @param fiado    vendas anotadas no fiado
 * @param recebido pagamentos de fiado recebidos
 */
public record Totais(long avista, long fiado, long recebido) {

    public static final Totais ZERO = new Totais(0, 0, 0);

    /** Tudo o que foi vendido: à vista + fiado. */
    public long vendido() {
        return avista + fiado;
    }

    /** Dinheiro que entrou no caixa: à vista + fiado recebido. */
    public long entrou() {
        return avista + recebido;
    }

    public static Totais de(Collection<Lancamento> lancamentos) {
        long avista = 0;
        long fiado = 0;
        long recebido = 0;
        for (Lancamento l : lancamentos) {
            switch (l.tipo()) {
                case AVISTA -> avista += l.valor();
                case FIADO -> fiado += l.valor();
                case PAGAMENTO -> recebido += l.valor();
            }
        }
        return new Totais(avista, fiado, recebido);
    }
}
