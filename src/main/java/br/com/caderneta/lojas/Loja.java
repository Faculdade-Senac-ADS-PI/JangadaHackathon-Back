package br.com.caderneta.lojas;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A loja é o "usuário" do sistema: entra com código + PIN e só enxerga os próprios dados. */
@Entity
@Table(name = "lojas")
public class Loja {

    @Id
    private UUID id = UUID.randomUUID();

    @Column(nullable = false, unique = true, length = 6)
    private String codigo;

    @Column(nullable = false, length = 100)
    private String pinHash;

    @Column(nullable = false, length = 60)
    private String nome = "";

    @Column(nullable = false, length = 80)
    private String pix = "";

    @Column(nullable = false)
    private boolean ativa = true;

    @Column(nullable = false)
    private Instant criadoEm = Instant.now();

    @Column(nullable = false)
    private Instant atualizadoEm = Instant.now();

    protected Loja() {
    }

    public Loja(String codigo, String pinHash, String nome, String pix) {
        this.codigo = codigo;
        this.pinHash = pinHash;
        this.nome = nome;
        this.pix = pix;
    }

    public UUID getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getPinHash() {
        return pinHash;
    }

    public String getNome() {
        return nome;
    }

    public String getPix() {
        return pix;
    }

    public boolean isAtiva() {
        return ativa;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public void alterarDados(String nome, String pix) {
        this.nome = nome;
        this.pix = pix;
        this.atualizadoEm = Instant.now();
    }
}
