package br.com.caderneta.lancamentos.infraestrutura;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import br.com.caderneta.lancamentos.aplicacao.ClienteConsulta;
import br.com.caderneta.lancamentos.aplicacao.ConsultarSituacoes;
import br.com.caderneta.lancamentos.aplicacao.DesfazerLancamento;
import br.com.caderneta.lancamentos.aplicacao.LancamentoRepositorio;
import br.com.caderneta.lancamentos.aplicacao.ListarLancamentosDoCliente;
import br.com.caderneta.lancamentos.aplicacao.LivroDaLoja;
import br.com.caderneta.lancamentos.aplicacao.RegistrarLancamento;
import br.com.caderneta.lancamentos.aplicacao.Transacao;

/**
 * Liga as peças: a camada de aplicação não conhece o Spring (não tem anotações), então é aqui, na borda,
 * que os casos de uso são criados e recebem as implementações das portas.
 */
@Configuration
class LancamentosConfig {

    @Bean
    RegistrarLancamento registrarLancamento(LancamentoRepositorio lancamentos, ClienteConsulta clientes,
            Transacao transacao, Clock relogio) {
        return new RegistrarLancamento(lancamentos, clientes, transacao, relogio);
    }

    @Bean
    ListarLancamentosDoCliente listarLancamentosDoCliente(LancamentoRepositorio lancamentos,
            ClienteConsulta clientes, Transacao transacao) {
        return new ListarLancamentosDoCliente(lancamentos, clientes, transacao);
    }

    @Bean
    DesfazerLancamento desfazerLancamento(LancamentoRepositorio lancamentos, Transacao transacao) {
        return new DesfazerLancamento(lancamentos, transacao);
    }

    @Bean
    ConsultarSituacoes consultarSituacoes(LivroDaLoja livro, Transacao transacao) {
        return new ConsultarSituacoes(livro, transacao);
    }
}
