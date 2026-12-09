package br.com.caderneta.assistente.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TextoTest {

    @Test
    void formataDinheiroEmReais() {
        assertThat(Texto.dinheiro(0)).isEqualTo("R$ 0,00");
        assertThat(Texto.dinheiro(5)).isEqualTo("R$ 0,05");
        assertThat(Texto.dinheiro(2050)).isEqualTo("R$ 20,50");
        assertThat(Texto.dinheiro(123456)).isEqualTo("R$ 1.234,56");
        assertThat(Texto.dinheiro(100_000_000)).isEqualTo("R$ 1.000.000,00");
        assertThat(Texto.dinheiro(-150)).isEqualTo("-R$ 1,50");
    }

    @Test
    void dizDiaNoSingularEDiasNoPlural() {
        assertThat(Texto.dias(0)).isEqualTo("0 dias");
        assertThat(Texto.dias(1)).isEqualTo("1 dia");
        assertThat(Texto.dias(12)).isEqualTo("12 dias");
    }
}
