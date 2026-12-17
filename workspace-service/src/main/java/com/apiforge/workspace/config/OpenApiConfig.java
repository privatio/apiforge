package com.apiforge.workspace.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI apiForgeOpenApi() {
        return new OpenAPI().info(new Info()
                .title("APIForge - Workspace Service")
                .version("v1")
                .description("Collections, saved requests, environments, runs and reports"));
    }
}
