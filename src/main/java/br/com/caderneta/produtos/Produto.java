package br.com.caderneta.produtos;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Um produto da tabela de preços, numa variante (ex.: "Arroz", "5 kg", R$ 28,00). */
@Entity
@Table(name = "produtos")
public class Produto {

    @Id
    private UUID id = UUID.randomUUID();

    @Column(name = "loja_id", nullable = false)
    private UUID lojaId;

    @Column(nullable = false, length = 60)
    private String nome;

    @Column(nullable = false, length = 30)
    private String variante = "";

    /** Preço em centavos. */
    @Column(nullable = false)
    private long preco;

    @Column(nullable = false)
    private Instant criadoEm = Instant.now();

    @Column(nullable = false)
    private Instant atualizadoEm = Instant.now();

    protected Produto() {
    }

    public Produto(UUID lojaId, String nome, String variante, long preco) {
        this.lojaId = lojaId;
        this.nome = nome;
        this.variante = variante;
        this.preco = preco;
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

    public String getVariante() {
        return variante;
    }

    public long getPreco() {
        return preco;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    /** Mesmo produto e variante, sem diferenciar maiúsculas (é o que o índice único do banco garante). */
    boolean mesmoQue(String outroNome, String outraVariante) {
        return nome.equalsIgnoreCase(outroNome) && variante.equalsIgnoreCase(outraVariante);
    }

    public void alterar(String nome, String variante, long preco) {
        this.nome = nome;
        this.variante = variante;
        this.preco = preco;
        this.atualizadoEm = Instant.now();
    }
}
