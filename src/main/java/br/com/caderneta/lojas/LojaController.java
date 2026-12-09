package br.com.caderneta.lojas;

import java.util.Map;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.caderneta.core.Campos;
import br.com.caderneta.core.Validador;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Dados da loja logada: nome e chave Pix. */
@Tag(name = "loja", description = "Dados da loja (nome e Pix)")
@RestController
@RequestMapping("/api/v1/loja")
public class LojaController {

    private final LojaRepository lojas;

    public LojaController(LojaRepository lojas) {
        this.lojas = lojas;
    }

    @GetMapping
    public LojaResponse ver(@AuthenticationPrincipal Loja atual) {
        return LojaResponse.de(atual);
    }

    /** Troca nome e/ou Pix. Campo não enviado fica como está; enviado vazio limpa o valor. */
    @PutMapping
    @Transactional
    public LojaResponse atualizar(@AuthenticationPrincipal Loja atual, @RequestBody Map<String, Object> corpo) {
        Validador v = new Validador();
        String nome = corpo.containsKey("nome") ? Campos.texto(v, "nome", corpo.get("nome"), 60, false) : atual.getNome();
        String pix = corpo.containsKey("pix") ? Campos.texto(v, "pix", corpo.get("pix"), 80, false) : atual.getPix();
        v.lancarSeHouverErros();

        Loja loja = lojas.findById(atual.getId()).orElseThrow();
        loja.alterarDados(nome, pix);
        return LojaResponse.de(loja);
    }
}
