package br.com.caderneta.demo;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Cria uma loja de DEMONSTRAÇÃO ("Mercearia Exemplo") para testar o app localmente ou na apresentação.
 * São os mesmos dados do botão "dados de exemplo" do app: Dona Maria, Seu Zé da Oficina, Carla, Pedrinho,
 * Tia Lúcia e as vendas à vista dos últimos 40 dias.
 *
 * Como usar (com o banco do docker compose ligado):
 *   ./mvnw spring-boot:run -Dspring-boot.run.arguments=--popular-demo     cria a loja (código DEMA22)
 *   ./mvnw spring-boot:run -Dspring-boot.run.arguments=--remover-demo     apaga a loja e tudo o que ela tem
 *
 * O PIN da loja demo é 1234, ou o valor de --demo-pin=NNNN. Os dados são fictícios; não deixe a loja demo
 * num banco de produção aberto ao público.
 */
@Component
public class PopularDemo implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PopularDemo.class);

    /** Código fixo da loja demo (só letras e números permitidos nos códigos). */
    public static final String CODIGO_DEMO = "DEMA22";
    static final String PIN_PADRAO = "1234";
    private static final long DIA_MS = Duration.ofDays(1).toMillis();

    /** Um lançamento de um cliente: dias atrás, tipo, valor em centavos e descrição. */
    private record Mov(int diasAtras, String tipo, long valor, String descricao) {
    }

    private record Pessoa(String nome, String telefone, List<Mov> movimentos) {
    }

    private static final List<Pessoa> PESSOAS = List.of(
            new Pessoa("Dona Maria", "85988887777", List.of(
                    new Mov(40, "fiado", 2350, "Arroz, feijão"), new Mov(33, "fiado", 1200, "Pão e leite"),
                    new Mov(20, "pagamento", 1500, ""))),
            new Pessoa("Seu Zé da Oficina", "", List.of(
                    new Mov(12, "fiado", 4500, "Botijão (parte)"), new Mov(5, "fiado", 890, "Café"))),
            new Pessoa("Carla", "85999990000", List.of(
                    new Mov(9, "fiado", 1800, "Frios"), new Mov(3, "pagamento", 1800, ""))),
            new Pessoa("Pedrinho", "", List.of(
                    new Mov(2, "fiado", 650, "Refrigerante"), new Mov(0, "fiado", 300, "Bombom"))),
            new Pessoa("Tia Lúcia", "85977776666", List.of(
                    new Mov(35, "fiado", 6000, "Compras do mês"), new Mov(6, "pagamento", 2000, ""))));

    /** Tabela de preços da mercearia exemplo: nome, variante e preço em centavos. */
    private record Preco(String nome, String variante, long preco) {
    }

    static final List<Preco> PRECOS = List.of(
            new Preco("Arroz", "1 kg", 650), new Preco("Arroz", "5 kg", 2800),
            new Preco("Feijão", "1 kg", 890), new Preco("Açúcar", "1 kg", 520),
            new Preco("Café", "250 g", 1290), new Preco("Café", "500 g", 2390),
            new Preco("Leite", "1 L", 550), new Preco("Pão francês", "unidade", 80),
            new Preco("Óleo", "900 ml", 790), new Preco("Ovos", "dúzia", 1100),
            new Preco("Refrigerante", "2 L", 990), new Preco("Refrigerante", "lata", 450),
            new Preco("Bombom", "", 150), new Preco("Botijão de gás", "13 kg", 11000));

    private static final int[] DIAS_VENDAS_A_VISTA =
            {0, 0, 1, 1, 2, 3, 3, 5, 6, 6, 8, 9, 12, 13, 15, 19, 22, 26, 29, 33, 36, 40};

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transacao;
    private final PasswordEncoder encoder;
    private final Clock relogio;

    public PopularDemo(JdbcTemplate jdbc, TransactionTemplate transacao, PasswordEncoder encoder, Clock relogio) {
        this.jdbc = jdbc;
        this.transacao = transacao;
        this.encoder = encoder;
        this.relogio = relogio;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (args.containsOption("popular-demo")) {
            List<String> pins = args.getOptionValues("demo-pin");
            String pin = pins == null || pins.isEmpty() ? PIN_PADRAO : pins.getFirst();
            int criados = popular(pin);
            if (criados > 0) {
                log.info("Loja de demonstração criada: código {} e PIN {} ({} lançamentos).", CODIGO_DEMO, pin, criados);
            } else {
                log.info("A loja de demonstração {} já existe; nada foi criado.", CODIGO_DEMO);
            }
        }
        if (args.containsOption("remover-demo")) {
            log.info("Removidos {} registros de demonstração.", remover());
        }
    }

    public int popular() {
        return popular(PIN_PADRAO);
    }

    /** Cria a loja demo se ainda não existir. Devolve quantos lançamentos foram criados (0 se já existia). */
    public int popular(String pin) {
        Integer criados = transacao.execute(status -> {
            Integer existe = jdbc.queryForObject("select count(*) from lojas where codigo = ?", Integer.class, CODIGO_DEMO);
            if (existe != null && existe > 0) {
                // loja criada antes da tabela de preços: ganha os produtos de exemplo uma vez
                UUID existente = jdbc.queryForObject("select id from lojas where codigo = ?", UUID.class, CODIGO_DEMO);
                Integer produtos = jdbc.queryForObject("select count(*) from produtos where loja_id = ?",
                        Integer.class, existente);
                if (produtos != null && produtos == 0) {
                    inserirPrecos(existente);
                }
                return 0;
            }
            Instant agora = relogio.instant();
            UUID lojaId = UUID.randomUUID();
            jdbc.update("insert into lojas (id, codigo, pin_hash, nome, pix) values (?, ?, ?, ?, ?)",
                    lojaId, CODIGO_DEMO, encoder.encode(pin), "Mercearia Exemplo", "");

            inserirPrecos(lojaId);
            int total = 0;
            for (Pessoa p : PESSOAS) {
                UUID clienteId = UUID.randomUUID();
                jdbc.update("insert into clientes (id, loja_id, nome, telefone, criado_em, atualizado_em) values (?, ?, ?, ?, ?, ?)",
                        clienteId, lojaId, p.nome(), p.telefone(), java.sql.Timestamp.from(agora.minusMillis(45 * DIA_MS)),
                        java.sql.Timestamp.from(agora));
                for (Mov m : p.movimentos()) {
                    inserirLancamento(lojaId, clienteId, m.tipo(), m.valor(), m.descricao(),
                            agora.minusMillis(m.diasAtras() * DIA_MS + 3_600_000L), agora);
                    total++;
                }
            }
            // Vendas à vista: mesmos valores e horários do app (valores em múltiplos de R$ 0,50).
            int contados = total;
            for (int dias : DIAS_VENDAS_A_VISTA) {
                long valor = 800 + Math.round(((dias * 7919L + contados * 104729L) % 6200) / 50.0) * 50;
                Instant data = agora.minusMillis(dias * DIA_MS + 7_200_000L + (contados % 5) * 900_000L);
                inserirLancamento(lojaId, null, "avista", valor, "", data, agora);
                contados++;
                total++;
            }
            return total;
        });
        return criados == null ? 0 : criados;
    }

    /** Apaga a loja demo e tudo o que ela tem (clientes e lançamentos saem junto). Devolve 1 se existia, senão 0. */
    public int remover() {
        Integer apagadas = transacao.execute(status ->
                jdbc.update("delete from lojas where codigo = ?", CODIGO_DEMO));
        return apagadas == null ? 0 : apagadas;
    }

    private void inserirPrecos(UUID lojaId) {
        for (Preco p : PRECOS) {
            jdbc.update("insert into produtos (id, loja_id, nome, variante, preco) values (?, ?, ?, ?, ?)",
                    UUID.randomUUID(), lojaId, p.nome(), p.variante(), p.preco());
        }
    }

    private void inserirLancamento(UUID lojaId, UUID clienteId, String tipo, long valor, String descricao,
            Instant data, Instant agora) {
        jdbc.update("insert into lancamentos (id, loja_id, cliente_id, tipo, valor, descricao, data, criado_em) "
                        + "values (?, ?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), lojaId, clienteId, tipo, valor, descricao, java.sql.Timestamp.from(data),
                java.sql.Timestamp.from(agora));
    }
}
