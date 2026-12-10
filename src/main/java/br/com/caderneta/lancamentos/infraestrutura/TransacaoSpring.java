package br.com.caderneta.lancamentos.infraestrutura;

import java.util.function.Supplier;

import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.caderneta.lancamentos.aplicacao.Transacao;

/** Adaptador: executa os casos de uso dentro de uma transação do Spring. */
@Component
public class TransacaoSpring implements Transacao {

    private final TransactionTemplate escrita;
    private final TransactionTemplate leitura;

    TransacaoSpring(PlatformTransactionManager gerenciador) {
        this.escrita = new TransactionTemplate(gerenciador);
        this.leitura = new TransactionTemplate(gerenciador);
        this.leitura.setReadOnly(true);
    }

    @Override
    public <T> T escrita(Supplier<T> trabalho) {
        return escrita.execute(status -> trabalho.get());
    }

    @Override
    public <T> T leitura(Supplier<T> trabalho) {
        return leitura.execute(status -> trabalho.get());
    }
}
