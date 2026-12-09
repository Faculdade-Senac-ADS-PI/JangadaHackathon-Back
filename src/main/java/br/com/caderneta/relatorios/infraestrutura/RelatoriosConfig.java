package br.com.caderneta.relatorios.infraestrutura;

import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import br.com.caderneta.lancamentos.aplicacao.LivroDaLoja;
import br.com.caderneta.lancamentos.aplicacao.Transacao;
import br.com.caderneta.relatorios.aplicacao.ObterResumoMes;

/** Liga o caso de uso do relatório às portas (a camada de aplicação não conhece o Spring). */
@Configuration
class RelatoriosConfig {

    @Bean
    ObterResumoMes obterResumoMes(LivroDaLoja livro, Transacao transacao, ZoneId fuso) {
        return new ObterResumoMes(livro, transacao, fuso);
    }
}
