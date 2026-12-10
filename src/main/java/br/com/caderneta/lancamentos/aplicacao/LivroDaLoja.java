package br.com.caderneta.lancamentos.aplicacao;

import java.util.List;
import java.util.UUID;

import br.com.caderneta.lancamentos.dominio.Lancamento;

/**
 * Porta de leitura: "o caderno inteiro" de uma loja. Usada pelos cálculos que olham todos os clientes
 * de uma vez (saldos, relatório do mês, assistente). Só traz o que está valendo: lançamentos desfeitos
 * e clientes apagados ficam de fora.
 */
public interface LivroDaLoja {

    /** Um cliente da loja (só os dados que os cálculos precisam). */
    record ClienteDoLivro(UUID id, String nome, String telefone) {
    }

    List<ClienteDoLivro> clientes(UUID lojaId);

    List<Lancamento> lancamentos(UUID lojaId);
}
