package br.com.caderneta.produtos;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.caderneta.lojas.Loja;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Tabela de preços da loja logada. */
@Tag(name = "produtos", description = "Tabela de preços (produtos e variantes)")
@RestController
@RequestMapping("/api/v1/produtos")
public class ProdutoController {

    private final ProdutoService produtos;

    public ProdutoController(ProdutoService produtos) {
        this.produtos = produtos;
    }

    /** A tabela inteira, em ordem alfabética de nome e variante. */
    @GetMapping
    public List<ProdutoResponse> listar(@AuthenticationPrincipal Loja loja) {
        return produtos.listar(loja.getId());
    }

    @PostMapping
    public ResponseEntity<ProdutoResponse> criar(@AuthenticationPrincipal Loja loja,
            @RequestBody Map<String, Object> corpo) {
        return ResponseEntity.status(HttpStatus.CREATED).body(produtos.criar(loja.getId(), corpo));
    }

    /**
     * Importa várias linhas de uma vez (planilha): {"itens": [{"nome", "variante", "preco"}]}.
     * Produto que já existe (mesmo nome e variante) só tem o preço trocado.
     */
    @PostMapping("/importar")
    public ImportacaoResponse importar(@AuthenticationPrincipal Loja loja, @RequestBody Map<String, Object> corpo) {
        return produtos.importar(loja.getId(), corpo);
    }

    @PutMapping("/{id}")
    public ProdutoResponse atualizar(@AuthenticationPrincipal Loja loja, @PathVariable UUID id,
            @RequestBody Map<String, Object> corpo) {
        return produtos.atualizar(loja.getId(), id, corpo);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@AuthenticationPrincipal Loja loja, @PathVariable UUID id) {
        produtos.remover(loja.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
