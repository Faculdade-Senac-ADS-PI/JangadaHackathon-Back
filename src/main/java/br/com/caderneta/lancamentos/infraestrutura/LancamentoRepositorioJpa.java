package br.com.caderneta.lancamentos.infraestrutura;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import br.com.caderneta.lancamentos.aplicacao.LancamentoRepositorio;
import br.com.caderneta.lancamentos.dominio.Lancamento;

/** Adaptador: guarda e busca lançamentos no banco com JPA, implementando a porta da camada de aplicação. */
@Component
class LancamentoRepositorioJpa implements LancamentoRepositorio {

    private final LancamentoJpaRepository jpa;

    LancamentoRepositorioJpa(LancamentoJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void salvar(UUID lojaId, Lancamento lancamento) {
        jpa.saveAndFlush(LancamentoEntity.de(lojaId, lancamento));
    }

    @Override
    public Optional<Lancamento> buscar(UUID lojaId, UUID id) {
        return jpa.findByLojaIdAndIdAndRemovidoFalse(lojaId, id).map(LancamentoEntity::paraDominio);
    }

    @Override
    public List<Lancamento> doCliente(UUID lojaId, UUID clienteId) {
        return jpa.findByLojaIdAndClienteIdAndRemovidoFalse(lojaId, clienteId).stream()
                .map(LancamentoEntity::paraDominio)
                .toList();
    }

    @Override
    public boolean desfazer(UUID lojaId, UUID id) {
        return jpa.desfazer(lojaId, id) > 0;
    }
}
