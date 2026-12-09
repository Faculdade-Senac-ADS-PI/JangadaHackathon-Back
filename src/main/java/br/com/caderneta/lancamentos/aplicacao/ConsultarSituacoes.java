package br.com.caderneta.lancamentos.aplicacao;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import br.com.caderneta.lancamentos.dominio.SituacaoCliente;
import br.com.caderneta.lancamentos.dominio.Situacoes;

/**
 * Caso de uso: saldo e "desde quando" de todos os clientes da loja. É a porta de entrada que
 * outros módulos (como a lista de clientes) usam, sem conhecer o domínio dos lançamentos.
 */
public class ConsultarSituacoes {

    /** O que os outros módulos enxergam da conta de um cliente. Saldo em centavos. */
    public record Resumo(long saldo, Instant desde, Instant ultimoMovimento) {

        public static final Resumo ZERADO = new Resumo(0, null, null);
    }

    private final LivroDaLoja livro;
    private final Transacao transacao;

    public ConsultarSituacoes(LivroDaLoja livro, Transacao transacao) {
        this.livro = livro;
        this.transacao = transacao;
    }

    /** A chave é o id do cliente; quem não tem lançamentos não aparece (vale {@link Resumo#ZERADO}). */
    public Map<UUID, Resumo> executar(UUID lojaId) {
        return transacao.leitura(() -> {
            Map<UUID, Resumo> resumos = new HashMap<>();
            Situacoes.porCliente(livro.lancamentos(lojaId)).forEach((id, s) -> resumos.put(id, resumir(s)));
            return resumos;
        });
    }

    private static Resumo resumir(SituacaoCliente s) {
        return new Resumo(s.saldo(), s.desde(), s.ultimo());
    }
}
