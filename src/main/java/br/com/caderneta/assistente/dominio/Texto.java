package br.com.caderneta.assistente.dominio;

/** Pedaços de texto em português simples usados nas explicações do assistente. */
public final class Texto {

    private Texto() {
    }

    /** Centavos em reais, ex.: 123456 vira "R$ 1.234,56". */
    public static String dinheiro(long centavos) {
        long abs = Math.abs(centavos);
        String reais = Long.toString(abs / 100);
        StringBuilder comPontos = new StringBuilder();
        for (int i = 0; i < reais.length(); i++) {
            if (i > 0 && (reais.length() - i) % 3 == 0) {
                comPontos.append('.');
            }
            comPontos.append(reais.charAt(i));
        }
        String texto = "R$ " + comPontos + "," + String.format("%02d", abs % 100);
        return centavos < 0 ? "-" + texto : texto;
    }

    /** "1 dia", "5 dias". */
    public static String dias(long dias) {
        return dias + (dias == 1 ? " dia" : " dias");
    }
}
