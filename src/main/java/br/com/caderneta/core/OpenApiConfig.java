package br.com.caderneta.core;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;

/** Documentação da API (Swagger). O botão "Authorize" aceita o token JWT do login. */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI cadernetaOpenApi(ObjectProvider<BuildProperties> build) {
        // A versão vem do pom.xml (única fonte da verdade); fora do Maven (ex.: algumas IDEs) cai em "dev".
        String versao = build.getIfAvailable() == null ? "dev" : build.getObject().getVersion();
        return new OpenAPI()
                .info(new Info()
                        .title("Caderneta API")
                        .version(versao)
                        .description("API do caderno de fiado digital para mercearias e pequeno comércio. "
                                + "A loja entra com código + PIN; valores em centavos; tudo isolado por loja."))
                .components(new Components().addSecuritySchemes("BearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("BearerAuth"))
                .addTagsItem(new Tag().name("auth").description("Criar loja, login e renovar token"))
                .addTagsItem(new Tag().name("loja").description("Dados da loja (nome e Pix)"))
                .addTagsItem(new Tag().name("clientes").description("Clientes e saldo devedor"))
                .addTagsItem(new Tag().name("lancamentos").description("Fiado, pagamento e venda à vista"))
                .addTagsItem(new Tag().name("relatorios").description("Resumo do mês"))
                .addTagsItem(new Tag().name("assistente").description("Quem cobrar hoje e risco por cliente"));
    }
}
