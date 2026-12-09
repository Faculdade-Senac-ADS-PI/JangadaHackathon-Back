package br.com.caderneta.relatorios.web;

import java.time.Clock;
import java.time.YearMonth;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.caderneta.core.ErroApi;
import br.com.caderneta.core.Validador;
import br.com.caderneta.lojas.Loja;
import br.com.caderneta.relatorios.aplicacao.ObterResumoMes;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Relatórios da loja logada. */
@Tag(name = "relatorios", description = "Resumo do mês")
@RestController
@RequestMapping("/api/v1/relatorios")
public class RelatorioController {

    private final ObterResumoMes obterResumoMes;
    private final Clock relogio;

    public RelatorioController(ObterResumoMes obterResumoMes, Clock relogio) {
        this.obterResumoMes = obterResumoMes;
        this.relogio = relogio;
    }

    /** Resumo de um mês. ano e mes (1 a 12) são opcionais; sem eles vale o mês atual. */
    @GetMapping("/mes")
    public ResumoMesResponse mes(@AuthenticationPrincipal Loja loja,
            @RequestParam(required = false) Integer ano, @RequestParam(required = false) Integer mes) {
        YearMonth atual = YearMonth.now(relogio.withZone(obterResumoMes.fuso()));
        Validador v = new Validador();
        if (ano != null && (ano < 2000 || ano > 2100)) {
            v.erro("ano", "Use um ano entre 2000 e 2100.");
        }
        if (mes != null && (mes < 1 || mes > 12)) {
            v.erro("mes", "Use um mês de 1 a 12.");
        }
        if (v.temErros()) {
            throw ErroApi.validacao(v.erros());
        }
        YearMonth escolhido = YearMonth.of(ano != null ? ano : atual.getYear(), mes != null ? mes : atual.getMonthValue());
        return ResumoMesResponse.de(obterResumoMes.executar(loja.getId(), escolhido));
    }
}
