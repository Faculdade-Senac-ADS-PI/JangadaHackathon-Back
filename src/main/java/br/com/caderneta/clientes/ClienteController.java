package br.com.caderneta.clientes;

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

/** Clientes da loja logada. */
@Tag(name = "clientes", description = "Clientes e saldo devedor")
@RestController
@RequestMapping("/api/v1/clientes")
public class ClienteController {

    private final ClienteService clientes;

    public ClienteController(ClienteService clientes) {
        this.clientes = clientes;
    }

    /** Lista com saldo (centavos) e "desde" (data do fiado mais antigo em aberto). */
    @GetMapping
    public List<ClienteResponse> listar(@AuthenticationPrincipal Loja loja) {
        return clientes.listar(loja.getId());
    }

    @PostMapping
    public ResponseEntity<ClienteResponse> criar(@AuthenticationPrincipal Loja loja,
            @RequestBody Map<String, Object> corpo) {
        return ResponseEntity.status(HttpStatus.CREATED).body(clientes.criar(loja.getId(), corpo));
    }

    @GetMapping("/{id}")
    public ClienteResponse detalhar(@AuthenticationPrincipal Loja loja, @PathVariable UUID id) {
        return clientes.detalhar(loja.getId(), id);
    }

    @PutMapping("/{id}")
    public ClienteResponse atualizar(@AuthenticationPrincipal Loja loja, @PathVariable UUID id,
            @RequestBody Map<String, Object> corpo) {
        return clientes.atualizar(loja.getId(), id, corpo);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@AuthenticationPrincipal Loja loja, @PathVariable UUID id) {
        clientes.remover(loja.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
