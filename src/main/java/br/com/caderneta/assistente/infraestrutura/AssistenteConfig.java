package br.com.caderneta.assistente.infraestrutura;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import br.com.caderneta.assistente.aplicacao.GerarInsights;
import br.com.caderneta.lancamentos.aplicacao.LivroDaLoja;
import br.com.caderneta.lancamentos.aplicacao.Transacao;

/** Liga o caso de uso do assistente às portas (a camada de aplicação não conhece o Spring). */
@Configuration
class AssistenteConfig {

    @Bean
    GerarInsights gerarInsights(LivroDaLoja livro, Transacao transacao, Clock relogio, ZoneId fuso) {
        return new GerarInsights(livro, transacao, relogio, fuso);
    }
}
