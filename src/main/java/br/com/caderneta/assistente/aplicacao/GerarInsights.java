package br.com.caderneta.assistente.aplicacao;

import java.time.Clock;
import java.time.ZoneId;
import java.util.UUID;

import br.com.caderneta.assistente.dominio.Assistente;
import br.com.caderneta.assistente.dominio.Insights;
import br.com.caderneta.assistente.dominio.Insights.ClienteInfo;
import br.com.caderneta.lancamentos.aplicacao.LivroDaLoja;
import br.com.caderneta.lancamentos.aplicacao.Transacao;

/** Caso de uso: o assistente olha o caderno da loja e diz quem cobrar hoje, o risco de cada um e o resumo do mês. */
public class GerarInsights {

    private final LivroDaLoja livro;
    private final Transacao transacao;
    private final Clock relogio;
    private final ZoneId fuso;

    public GerarInsights(LivroDaLoja livro, Transacao transacao, Clock relogio, ZoneId fuso) {
        this.livro = livro;
        this.transacao = transacao;
        this.relogio = relogio;
        this.fuso = fuso;
    }

    public Insights executar(UUID lojaId) {
        return transacao.leitura(() -> {
            var clientes = livro.clientes(lojaId).stream()
                    .map(c -> new ClienteInfo(c.id(), c.nome(), c.telefone()))
                    .toList();
            return Assistente.analisar(clientes, livro.lancamentos(lojaId), relogio.instant(), fuso);
        });
    }
}
