package br.com.caderneta.lancamentos.aplicacao;

import java.util.UUID;

/** Porta: este módulo só precisa saber se o cliente existe (e é dessa loja); o resto é do módulo de clientes. */
public interface ClienteConsulta {

    boolean existe(UUID lojaId, UUID clienteId);
}
