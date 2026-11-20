package com.taskflow.task.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {

    @Bean
    OpenAPI taskServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("TaskFlow Task Service API")
                        .version("v1")
                        .description("Task management API. Public endpoints use bearer JWT. Internal endpoints "
                                + "under /internal require X-Internal-Token and are available only through direct "
                                + "service-to-service calls; they must not be exposed by the API Gateway."))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT"))
                        .addSecuritySchemes("internalToken", new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-Internal-Token")));
    }
}
