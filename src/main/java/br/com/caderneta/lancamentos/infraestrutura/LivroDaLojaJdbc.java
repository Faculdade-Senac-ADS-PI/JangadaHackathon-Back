package br.com.caderneta.lancamentos.infraestrutura;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import br.com.caderneta.lancamentos.aplicacao.ClienteConsulta;
import br.com.caderneta.lancamentos.aplicacao.LivroDaLoja;
import br.com.caderneta.lancamentos.dominio.Lancamento;
import br.com.caderneta.lancamentos.dominio.TipoLancamento;

/**
 * Adaptador de leitura: lê direto das tabelas com SQL, sem depender das classes do módulo de clientes.
 * Lançamentos de clientes apagados ficam de fora (apagar o cliente tira a conta dele de todos os cálculos).
 */
@Component
class LivroDaLojaJdbc implements LivroDaLoja, ClienteConsulta {

    private final JdbcTemplate jdbc;

    LivroDaLojaJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ClienteDoLivro> clientes(UUID lojaId) {
        return jdbc.query("select id, nome, telefone from clientes where loja_id = ? and not removido order by lower(nome)",
                (rs, n) -> new ClienteDoLivro(rs.getObject("id", UUID.class), rs.getString("nome"),
                        rs.getString("telefone")),
                lojaId);
    }

    @Override
    public List<Lancamento> lancamentos(UUID lojaId) {
        return jdbc.query("""
                select l.id, l.cliente_id, l.tipo, l.valor, l.descricao, l.data, l.criado_em
                from lancamentos l
                left join clientes c on c.id = l.cliente_id
                where l.loja_id = ? and not l.removido and (l.cliente_id is null or not c.removido)
                order by l.data, l.criado_em
                """,
                (rs, n) -> new Lancamento(rs.getObject("id", UUID.class), rs.getObject("cliente_id", UUID.class),
                        TipoLancamento.de(rs.getString("tipo")).orElseThrow(), rs.getLong("valor"),
                        rs.getString("descricao"), rs.getObject("data", OffsetDateTime.class).toInstant(),
                        rs.getObject("criado_em", OffsetDateTime.class).toInstant()),
                lojaId);
    }

    @Override
    public boolean existe(UUID lojaId, UUID clienteId) {
        Boolean existe = jdbc.queryForObject(
                "select exists (select 1 from clientes where id = ? and loja_id = ? and not removido)",
                Boolean.class, clienteId, lojaId);
        return Boolean.TRUE.equals(existe);
    }
}
