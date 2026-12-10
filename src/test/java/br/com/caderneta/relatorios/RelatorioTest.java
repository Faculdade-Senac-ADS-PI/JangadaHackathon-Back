package br.com.caderneta.relatorios;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.YearMonth;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import br.com.caderneta.TesteApi;

/** GET /relatorios/mes pela API (os cálculos em si são testados em Java puro). */
class RelatorioTest extends TesteApi {

    @Test
    void resumoDoMesComTotaisIndicadoresEDias() throws Exception {
        Sessao loja = criarLoja();
        String maria = criarCliente(loja, "Dona Maria");
        lancar(loja, maria, "fiado", 4000, "2026-11-20T13:00:00Z"); // em aberto antes do mês
        lancar(loja, null, "avista", 1000, "2026-12-03T13:00:00Z");
        lancar(loja, null, "avista", 500, "2026-12-03T18:00:00Z");
        lancar(loja, maria, "fiado", 2000, "2026-12-03T14:00:00Z");
        lancar(loja, maria, "pagamento", 3000, "2026-12-05T13:00:00Z");
        var desfeito = lancar(loja, null, "avista", 999, "2026-12-06T13:00:00Z");
        deleteComo("/api/v1/lancamentos/" + desfeito.get("id").asString(), loja).andExpect(status().isNoContent());

        getComo("/api/v1/relatorios/mes?ano=2026&mes=12", loja).andExpect(status().isOk())
                .andExpect(jsonPath("$.ano").value(2026))
                .andExpect(jsonPath("$.mes").value(12))
                .andExpect(jsonPath("$.avista").value(1500))
                .andExpect(jsonPath("$.fiado").value(2000))
                .andExpect(jsonPath("$.recebido").value(3000))
                .andExpect(jsonPath("$.vendido").value(3500))
                .andExpect(jsonPath("$.entrou").value(4500))
                .andExpect(jsonPath("$.a_receber").value(3000))
                .andExpect(jsonPath("$.taxa_recuperacao").value(0.5))
                .andExpect(jsonPath("$.dias_medios").doesNotExist())
                // dias com movimento, do mais recente; o dia 6 só tinha lançamento desfeito
                .andExpect(jsonPath("$.dias.length()").value(2))
                .andExpect(jsonPath("$.dias[0].dia").value("2026-12-05"))
                .andExpect(jsonPath("$.dias[1].dia").value("2026-12-03"))
                .andExpect(jsonPath("$.dias[1].vendido").value(3500))
                .andExpect(jsonPath("$.dias[1].fiado").value(2000))
                .andExpect(jsonPath("$.dias[1].falta_fiado").value(2000))
                .andExpect(jsonPath("$.dias[1].lancamentos.length()").value(3))
                // dentro do dia, o mais recente primeiro (18h à vista)
                .andExpect(jsonPath("$.dias[1].lancamentos[0].tipo").value("avista"))
                .andExpect(jsonPath("$.dias[1].lancamentos[0].cliente_nome").doesNotExist())
                .andExpect(jsonPath("$.dias[1].lancamentos[1].cliente_nome").value("Dona Maria"))
                .andExpect(jsonPath("$.dias[1].lancamentos[1].falta").value(2000));

        getComo("/api/v1/relatorios/mes?ano=2026&mes=11", loja)
                .andExpect(jsonPath("$.fiado").value(4000)).andExpect(jsonPath("$.a_receber").value(4000));
    }

    @Test
    void faltaFiadoDescontaPagamentoParcial() throws Exception {
        Sessao loja = criarLoja();
        String maria = criarCliente(loja, "Maria");
        lancar(loja, maria, "fiado", 10000, "2026-12-07T12:00:00Z");
        lancar(loja, maria, "fiado", 300, "2026-12-07T13:00:00Z");
        lancar(loja, maria, "pagamento", 5000, "2026-12-07T14:00:00Z");

        getComo("/api/v1/relatorios/mes?ano=2026&mes=12", loja)
                .andExpect(jsonPath("$.dias[0].fiado").value(10300))
                .andExpect(jsonPath("$.dias[0].falta_fiado").value(5300));
    }

    @Test
    void diasMediosContaOsFiadosQuitados() throws Exception {
        Sessao loja = criarLoja();
        String maria = criarCliente(loja, "Maria");
        lancar(loja, maria, "fiado", 1000, "2026-12-01T12:00:00Z");
        lancar(loja, maria, "pagamento", 1000, "2026-12-11T12:00:00Z");

        getComo("/api/v1/relatorios/mes?ano=2026&mes=12", loja).andExpect(jsonPath("$.dias_medios").value(10.0));
    }

    @Test
    void semParametrosVaiParaOMesAtualEMesVazioEhZerado() throws Exception {
        Sessao loja = criarLoja();
        YearMonth agora = YearMonth.now(ZoneId.of("America/Sao_Paulo"));

        getComo("/api/v1/relatorios/mes", loja).andExpect(status().isOk())
                .andExpect(jsonPath("$.ano").value(agora.getYear()))
                .andExpect(jsonPath("$.mes").value(agora.getMonthValue()))
                .andExpect(jsonPath("$.vendido").value(0))
                .andExpect(jsonPath("$.taxa_recuperacao").doesNotExist())
                .andExpect(jsonPath("$.dias.length()").value(0));
    }

    @Test
    void validaAnoEMes() throws Exception {
        Sessao loja = criarLoja();
        getComo("/api/v1/relatorios/mes?ano=2026&mes=13", loja).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.mes[0]").value("Use um mês de 1 a 12."));
        getComo("/api/v1/relatorios/mes?mes=0", loja).andExpect(status().isBadRequest());
        getComo("/api/v1/relatorios/mes?ano=1999", loja).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.ano").exists());
        getComo("/api/v1/relatorios/mes?mes=abc", loja).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value(true)).andExpect(jsonPath("$.detalhes.mes").exists());
    }
}
