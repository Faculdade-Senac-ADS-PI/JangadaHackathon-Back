package br.com.caderneta.lancamentos.web;

import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.caderneta.core.Campos;
import br.com.caderneta.core.ErroHandler;
import br.com.caderneta.core.Validador;
import br.com.caderneta.lancamentos.aplicacao.DesfazerLancamento;
import br.com.caderneta.lancamentos.aplicacao.ListarLancamentosDoCliente;
import br.com.caderneta.lancamentos.aplicacao.RegistrarLancamento;
import br.com.caderneta.lancamentos.dominio.LancamentoExcecao;
import br.com.caderneta.lojas.Loja;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Fiado, pagamento e venda à vista (todas as rotas exigem login e só enxergam a loja do token).
 * Esta é a camada web: lê a requisição, chama o caso de uso e devolve o JSON. Nenhuma regra mora aqui.
 */
@Tag(name = "lancamentos", description = "Fiado, pagamento e venda à vista")
@RestController
@RequestMapping("/api/v1")
public class LancamentoController {

    private final RegistrarLancamento registrar;
    private final ListarLancamentosDoCliente listar;
    private final DesfazerLancamento desfazer;

    public LancamentoController(RegistrarLancamento registrar, ListarLancamentosDoCliente listar,
            DesfazerLancamento desfazer) {
        this.registrar = registrar;
        this.listar = listar;
        this.desfazer = desfazer;
    }

    /**
     * Anota um lançamento: {"tipo": "fiado|pagamento|avista", "valor": 1500 (centavos),
     * "cliente_id": "...", "descricao": "...", "data": "2026-12-07T15:30:00Z"}.
     * cliente_id é obrigatório em fiado e pagamento e proibido na venda à vista; data é opcional (padrão: agora).
     */
    @PostMapping("/lancamentos")
    public ResponseEntity<LancamentoResponse> criar(@AuthenticationPrincipal Loja loja,
            @RequestBody Map<String, Object> corpo) {
        // Aqui só se confere o FORMATO dos campos; as regras de negócio (valor, tipo, cliente) são do domínio.
        Validador v = new Validador();
        UUID clienteId = corpo.get("cliente_id") == null ? null : Campos.uuid(v, "cliente_id", corpo.get("cliente_id"));
        Long valor = corpo.get("valor") == null ? null : Campos.inteiro(v, "valor", corpo.get("valor"));
        var data = Campos.instante(v, "data", corpo.get("data"));
        Object descricao = corpo.get("descricao");
        if (descricao != null && !(descricao instanceof String)) {
            v.erro("descricao", "Não é um texto válido.");
        }
        Object tipo = corpo.get("tipo");
        if (tipo != null && !(tipo instanceof String)) {
            v.erro("tipo", "Não é um texto válido.");
        }
        v.lancarSeHouverErros();

        var r = registrar.executar(new RegistrarLancamento.Comando(loja.getId(), clienteId,
                (String) tipo, valor, (String) descricao, data));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(LancamentoResponse.de(r.lancamento(), r.falta(), r.saldoCliente()));
    }

    /** Extrato do cliente: saldo, desde quando deve e os lançamentos, do mais recente para o mais antigo. */
    @GetMapping("/clientes/{id}/lancamentos")
    public ExtratoResponse extrato(@AuthenticationPrincipal Loja loja, @PathVariable UUID id) {
        return ExtratoResponse.de(listar.executar(loja.getId(), id));
    }

    /** Desfaz um lançamento (204). Os saldos voltam ao que eram antes dele. */
    @DeleteMapping("/lancamentos/{id}")
    public ResponseEntity<Void> desfazer(@AuthenticationPrincipal Loja loja, @PathVariable UUID id) {
        desfazer.executar(loja.getId(), id);
        return ResponseEntity.noContent().build();
    }

    /** Traduz as violações de regra do domínio para o formato de erro da API (404 ou 400). */
    @ExceptionHandler(LancamentoExcecao.class)
    ResponseEntity<Map<String, Object>> regraViolada(LancamentoExcecao e) {
        if (e.tipo() == LancamentoExcecao.Tipo.NAO_ENCONTRADO) {
            return ResponseEntity.status(404).body(ErroHandler.corpo(404, null, null));
        }
        Validador v = new Validador();
        e.erros().forEach(v::erro);
        return ResponseEntity.status(400).body(ErroHandler.corpo(400, "Erro de validacao", v.erros()));
    }
}
