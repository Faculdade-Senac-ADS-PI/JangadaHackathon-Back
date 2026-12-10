package br.com.caderneta.core;

import java.net.URI;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

/**
 * Em produção o banco vem de uma única variável, DATABASE_URL, no formato
 * postgresql://usuario:senha@host:porta/banco (Supabase/Neon) (Railway, Supabase, Neon).
 * O JDBC precisa de outro formato, então a conversão é feita aqui.
 *
 * Detalhes importantes do pooler de transações do Supabase (porta 6543):
 *  - prepareThreshold=0: ele não aceita prepared statements persistentes;
 *  - sslmode=require: a conexão é criptografada (só mude com DB_SSLMODE=disable para testar localmente);
 *  - pool pequeno: o plano gratuito tem poucas conexões.
 */
@Configuration
@Profile("prod")
class DataSourceProducao {

    @Bean
    DataSource dataSource(@Value("${DATABASE_URL}") String databaseUrl,
            @Value("${DB_SSLMODE:require}") String sslmode) {
        URI uri = URI.create(databaseUrl.trim());
        if (uri.getHost() == null || uri.getUserInfo() == null) {
            throw new IllegalStateException(
                    "DATABASE_URL inválida. Use o formato postgresql://usuario:senha@host:porta/banco");
        }
        String[] credenciais = uri.getUserInfo().split(":", 2);
        int porta = uri.getPort() > 0 ? uri.getPort() : 5432;
        String banco = uri.getPath() == null || uri.getPath().length() <= 1
                ? "postgres"
                : uri.getPath().substring(1);

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:postgresql://" + uri.getHost() + ":" + porta + "/" + banco
                + "?sslmode=" + sslmode + "&prepareThreshold=0");
        config.setUsername(credenciais[0]);
        config.setPassword(credenciais.length > 1 ? credenciais[1] : "");
        config.setMaximumPoolSize(5);
        config.setMinimumIdle(1);
        config.setPoolName("caderneta");
        return new HikariDataSource(config);
    }
}
