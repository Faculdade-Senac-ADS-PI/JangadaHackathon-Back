package br.com.caderneta.assistente.dominio;

/** Quão urgente é cobrar um cliente. Em ordem crescente de urgência. */
public enum Risco {
    BOM_PAGADOR("bom_pagador", "Bom pagador"),
    ATENCAO("atencao", "Atenção"),
    COBRAR_JA("cobrar_ja", "Cobrar já");

    private final String codigo;
    private final String rotulo;

    Risco(String codigo, String rotulo) {
        this.codigo = codigo;
        this.rotulo = rotulo;
    }

    /** Texto usado na API. */
    public String codigo() {
        return codigo;
    }

    /** Texto para mostrar na tela, em português simples. */
    public String rotulo() {
        return rotulo;
    }
}
