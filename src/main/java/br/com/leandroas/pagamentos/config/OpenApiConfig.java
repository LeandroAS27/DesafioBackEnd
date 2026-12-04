package br.com.leandroas.pagamentos.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String NOME_ESQUEMA = "chaveApi";

    @Bean
    public OpenAPI configurarOpenApi() {
        SecurityScheme esquema = new SecurityScheme()
            .type(SecurityScheme.Type.APIKEY)
            .in(SecurityScheme.In.HEADER)
            .name("X-API-Key")
            .description("Chave do cliente; nunca informar credenciais do gateway.");
        return new OpenAPI()
            .info(new Info().title("API de pagamentos").version("v1")
                .description("Scaffolding CTM Holdings. Gateway Juntos Se Faz em modo stub local."))
            .components(new Components().addSecuritySchemes(NOME_ESQUEMA, esquema))
            .addSecurityItem(new SecurityRequirement().addList(NOME_ESQUEMA));
    }
}
