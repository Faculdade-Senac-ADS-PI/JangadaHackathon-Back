package br.com.caderneta.lancamentos.infraestrutura;

import java.time.Instant;
import java.util.UUID;

import br.com.caderneta.lancamentos.dominio.Lancamento;
import br.com.caderneta.lancamentos.dominio.TipoLancamento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Como um lançamento é guardado no banco (tabela lancamentos). É só o "formato de gravação":
 * as regras ficam em {@link Lancamento}. Loja e cliente são colunas simples, sem depender das
 * entidades de outros módulos.
 */
@Entity
@Table(name = "lancamentos")
public class LancamentoEntity {

    @Id
    private UUID id;

    @Column(name = "loja_id", nullable = false)
    private UUID lojaId;

    @Column(name = "cliente_id")
    private UUID clienteId;

    @Column(nullable = false, length = 10)
    private String tipo;

    @Column(nullable = false)
    private long valor;

    @Column(nullable = false, length = 100)
    private String descricao;

    @Column(nullable = false)
    private Instant data;

    @Column(nullable = false)
    private boolean removido;

    @Column(nullable = false)
    private Instant criadoEm;

    protected LancamentoEntity() {
    }

    static LancamentoEntity de(UUID lojaId, Lancamento l) {
        LancamentoEntity e = new LancamentoEntity();
        e.id = l.id();
        e.lojaId = lojaId;
        e.clienteId = l.clienteId();
        e.tipo = l.tipo().codigo();
        e.valor = l.valor();
        e.descricao = l.descricao();
        e.data = l.data();
        e.criadoEm = l.criadoEm();
        return e;
    }

    Lancamento paraDominio() {
        return new Lancamento(id, clienteId, TipoLancamento.de(tipo).orElseThrow(), valor, descricao, data, criadoEm);
    }
}
