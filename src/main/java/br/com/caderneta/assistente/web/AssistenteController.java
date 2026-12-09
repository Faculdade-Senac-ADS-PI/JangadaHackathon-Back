package br.com.caderneta.assistente.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.caderneta.assistente.aplicacao.GerarInsights;
import br.com.caderneta.lojas.Loja;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Assistente financeiro da loja logada (regras fixas, sem IA). */
@Tag(name = "assistente", description = "Quem cobrar hoje e risco por cliente")
@RestController
@RequestMapping("/api/v1/assistente")
public class AssistenteController {

    private final GerarInsights gerarInsights;

    public AssistenteController(GerarInsights gerarInsights) {
        this.gerarInsights = gerarInsights;
    }

    /** Quem cobrar hoje (priorizado), risco de cada cliente e resumo do mês, cada um com o porquê. */
    @GetMapping("/insights")
    public InsightsResponse insights(@AuthenticationPrincipal Loja loja) {
        return InsightsResponse.de(gerarInsights.executar(loja.getId()));
    }
}
