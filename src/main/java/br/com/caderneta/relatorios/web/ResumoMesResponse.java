package br.com.caderneta.relatorios.web;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import br.com.caderneta.relatorios.aplicacao.ObterResumoMes.Relatorio;
import br.com.caderneta.relatorios.dominio.ResumoMes;
import br.com.caderneta.relatorios.dominio.Totais;

/**
 * Resumo do mês. Tudo em centavos, exceto taxa_recuperacao (0 a 1, ou mais se recebeu além do mês) e dias_medios.
 * taxa_recuperacao e dias_medios são null quando não há base para calcular.
 */
public record ResumoMesResponse(int ano, int mes, long avista, long fiado, long recebido, long vendido, long entrou,
        long aReceber, Double taxaRecuperacao, Double diasMedios, List<DiaResponse> dias) {

    public record DiaResponse(LocalDate dia, long avista, long fiado, long recebido, long vendido, long entrou,
            long faltaFiado, List<LinhaResponse> lancamentos) {
    }

    /** @param falta só no fiado: quanto ainda falta pagar dele */
    public record LinhaResponse(UUID id, UUID clienteId, String clienteNome, String tipo, long valor,
            String descricao, Instant data, Long falta) {
    }

    static ResumoMesResponse de(Relatorio r) {
        ResumoMes m = r.resumo();
        Totais t = m.totais();
        List<DiaResponse> dias = m.dias().stream().map(d -> diaDe(d, r.nomesDosClientes())).toList();
        return new ResumoMesResponse(m.mes().getYear(), m.mes().getMonthValue(), t.avista(), t.fiado(),
                t.recebido(), t.vendido(), t.entrou(), m.aReceber(), m.taxaRecuperacao(), m.diasMedios(), dias);
    }

    private static DiaResponse diaDe(ResumoMes.Dia d, Map<UUID, String> nomes) {
        Totais t = d.totais();
        List<LinhaResponse> linhas = d.lancamentos().stream()
                .map(li -> new LinhaResponse(li.lancamento().id(), li.lancamento().clienteId(),
                        li.lancamento().clienteId() == null ? null : nomes.get(li.lancamento().clienteId()),
                        li.lancamento().tipo().codigo(), li.lancamento().valor(), li.lancamento().descricao(),
                        li.lancamento().data(), li.falta()))
                .toList();
        return new DiaResponse(d.dia(), t.avista(), t.fiado(), t.recebido(), t.vendido(), t.entrou(),
                d.faltaFiado(), linhas);
    }
}
