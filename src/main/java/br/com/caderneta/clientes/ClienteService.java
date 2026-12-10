package br.com.caderneta.clientes;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.caderneta.core.Campos;
import br.com.caderneta.core.ErroApi;
import br.com.caderneta.core.Validador;
import br.com.caderneta.lancamentos.aplicacao.ConsultarSituacoes;
import br.com.caderneta.lancamentos.aplicacao.ConsultarSituacoes.Resumo;

/** Cadastro de clientes da loja. Toda consulta é filtrada pela loja: cliente de outra loja "não existe". */
@Service
public class ClienteService {

    private final ClienteRepository clientes;
    private final ConsultarSituacoes situacoes;

    public ClienteService(ClienteRepository clientes, ConsultarSituacoes situacoes) {
        this.clientes = clientes;
        this.situacoes = situacoes;
    }

    /** Todos os clientes da loja, em ordem alfabética, já com saldo e "desde quando". */
    @Transactional(readOnly = true)
    public List<ClienteResponse> listar(UUID lojaId) {
        Map<UUID, Resumo> resumos = situacoes.executar(lojaId);
        return clientes.listarDaLoja(lojaId).stream()
                .map(c -> ClienteResponse.de(c, resumos.getOrDefault(c.getId(), Resumo.ZERADO)))
                .toList();
    }

    @Transactional(readOnly = true)
    public ClienteResponse detalhar(UUID lojaId, UUID id) {
        Cliente cliente = buscar(lojaId, id);
        Resumo resumo = situacoes.executar(lojaId).getOrDefault(id, Resumo.ZERADO);
        return ClienteResponse.de(cliente, resumo);
    }

    @Transactional
    public ClienteResponse criar(UUID lojaId, Map<String, Object> corpo) {
        Validador v = new Validador();
        String nome = Campos.texto(v, "nome", corpo.get("nome"), 60, true);
        String telefone = Campos.texto(v, "telefone", corpo.get("telefone"), 30, false);
        v.lancarSeHouverErros();

        Cliente criado = clientes.saveAndFlush(new Cliente(lojaId, nome, telefone));
        return ClienteResponse.de(criado, Resumo.ZERADO);
    }

    /** Troca nome e/ou telefone. Campo não enviado fica como está. */
    @Transactional
    public ClienteResponse atualizar(UUID lojaId, UUID id, Map<String, Object> corpo) {
        Cliente cliente = buscar(lojaId, id);
        Validador v = new Validador();
        String nome = corpo.containsKey("nome")
                ? Campos.texto(v, "nome", corpo.get("nome"), 60, true) : cliente.getNome();
        String telefone = corpo.containsKey("telefone")
                ? Campos.texto(v, "telefone", corpo.get("telefone"), 30, false) : cliente.getTelefone();
        v.lancarSeHouverErros();

        cliente.alterar(nome, telefone);
        Resumo resumo = situacoes.executar(lojaId).getOrDefault(id, Resumo.ZERADO);
        return ClienteResponse.de(cliente, resumo);
    }

    /** Apaga o cliente (remoção lógica): ele e a conta dele saem de todas as listas e cálculos. */
    @Transactional
    public void remover(UUID lojaId, UUID id) {
        buscar(lojaId, id).remover();
    }

    private Cliente buscar(UUID lojaId, UUID id) {
        return clientes.findByIdAndLojaIdAndRemovidoFalse(id, lojaId).orElseThrow(ErroApi::naoEncontrado);
    }
}
