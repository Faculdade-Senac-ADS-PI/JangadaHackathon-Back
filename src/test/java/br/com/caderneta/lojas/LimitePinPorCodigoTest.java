package br.com.caderneta.lojas;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import br.com.caderneta.TesteApi;

/**
 * Um PIN de 4 dígitos tem só 10 mil combinações, então o servidor também limita as tentativas contra
 * o MESMO código de loja, venham de qual IP vierem.
 */
@TestPropertySource(properties = {"caderneta.limites.login=100/min", "caderneta.limites.pin-por-codigo=3/hour"})
class LimitePinPorCodigoTest extends TesteApi {

    @Test
    void depoisDeTresTentativasOCodigoFicaTravadoMesmoComOPinCerto() throws Exception {
        Sessao loja = criarLoja();
        for (int i = 0; i < 3; i++) {
            postJson("/api/v1/auth/login", mapa("codigo", loja.codigo(), "pin", "0000"))
                    .andExpect(status().isUnauthorized());
        }
        postJson("/api/v1/auth/login", mapa("codigo", loja.codigo(), "pin", PIN))
                .andExpect(status().isTooManyRequests());

        // outra loja não é afetada
        Sessao outra = criarLoja();
        postJson("/api/v1/auth/login", mapa("codigo", outra.codigo(), "pin", PIN)).andExpect(status().isOk());
    }
}
