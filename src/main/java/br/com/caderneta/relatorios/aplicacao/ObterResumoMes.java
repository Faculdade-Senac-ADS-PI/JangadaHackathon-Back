package br.com.caderneta.relatorios.aplicacao;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import br.com.caderneta.lancamentos.aplicacao.LivroDaLoja;
import br.com.caderneta.lancamentos.aplicacao.LivroDaLoja.ClienteDoLivro;
import br.com.caderneta.lancamentos.aplicacao.Transacao;
import br.com.caderneta.relatorios.dominio.CalculadoraDeResumo;
import br.com.caderneta.relatorios.dominio.ResumoMes;

/** Caso de uso: o resumo de um mês da loja (totais, a receber, taxa de recuperação e dias com movimento). */
public class ObterResumoMes {

    /** O resumo mais os nomes dos clientes (para a tela mostrar "Dona Maria" em vez de um id). */
    public record Relatorio(ResumoMes resumo, Map<UUID, String> nomesDosClientes) {
    }

    private final LivroDaLoja livro;
    private final Transacao transacao;
    private final ZoneId fuso;

    public ObterResumoMes(LivroDaLoja livro, Transacao transacao, ZoneId fuso) {
        this.livro = livro;
        this.transacao = transacao;
        this.fuso = fuso;
    }

    public Relatorio executar(UUID lojaId, YearMonth mes) {
        return transacao.leitura(() -> {
            ResumoMes resumo = CalculadoraDeResumo.calcular(livro.lancamentos(lojaId), mes, fuso);
            Map<UUID, String> nomes = new HashMap<>();
            for (ClienteDoLivro c : livro.clientes(lojaId)) {
                nomes.put(c.id(), c.nome());
            }
            return new Relatorio(resumo, nomes);
        });
    }

    public ZoneId fuso() {
        return fuso;
    }
}
