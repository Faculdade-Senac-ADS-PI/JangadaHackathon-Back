package br.com.caderneta.clientes;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Cliente da loja (quem compra fiado). A remoção é lógica, só para permitir desfazer. */
@Entity
@Table(name = "clientes")
public class Cliente {

    @Id
    private UUID id = UUID.randomUUID();

    @Column(name = "loja_id", nullable = false)
    private UUID lojaId;

    @Column(nullable = false, length = 60)
    private String nome;

    @Column(nullable = false, length = 30)
    private String telefone = "";

    @Column(nullable = false)
    private boolean removido;

    @Column(nullable = false)
    private Instant criadoEm = Instant.now();

    @Column(nullable = false)
    private Instant atualizadoEm = Instant.now();

    protected Cliente() {
    }

    public Cliente(UUID lojaId, String nome, String telefone) {
        this.lojaId = lojaId;
        this.nome = nome;
        this.telefone = telefone;
    }

    public UUID getId() {
        return id;
    }

    public UUID getLojaId() {
        return lojaId;
    }

    public String getNome() {
        return nome;
    }

    public String getTelefone() {
        return telefone;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public void alterar(String nome, String telefone) {
        this.nome = nome;
        this.telefone = telefone;
        this.atualizadoEm = Instant.now();
    }

    public void remover() {
        this.removido = true;
        this.atualizadoEm = Instant.now();
    }
}
