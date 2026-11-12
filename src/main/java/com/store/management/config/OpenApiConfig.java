package com.store.management.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI metadata. Swagger UI is served at /swagger-ui/index.html.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI storeManagementOpenApi(@Value("${info.app.version:1.0.0}") String version) {
        return new OpenAPI()
                .info(new Info()
                        .title("Store Management API")
                        .version(version)
                        .description("""
                                REST API for managing store products, categories and inventory.
                                All error responses share the same JSON structure (timestamp, status,
                                error, message, path and optional fieldErrors).""")
                        .license(new License().name("For academic use")));
    }
}
