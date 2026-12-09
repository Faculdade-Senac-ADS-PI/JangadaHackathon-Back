package br.com.caderneta.lancamentos.aplicacao;

import java.util.function.Supplier;

/** Porta: executa um bloco de trabalho dentro de uma transação, sem os casos de uso conhecerem o framework. */
public interface Transacao {

    <T> T escrita(Supplier<T> trabalho);

    <T> T leitura(Supplier<T> trabalho);
}
