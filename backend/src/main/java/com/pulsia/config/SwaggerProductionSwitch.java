package com.pulsia.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

/**
 * Con APP_ENV=prod apaga Swagger UI y /v3/api-docs: en producción no hace falta publicar el mapa de la API.
 * La fuente se agrega al final, así que se puede volver a prender a propósito con
 * SPRINGDOC_API_DOCS_ENABLED=true y SPRINGDOC_SWAGGER_UI_ENABLED=true.
 * Registrado en META-INF/spring.factories.
 */
public class SwaggerProductionSwitch implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String env = environment.getProperty("app.env", "dev");
        if ("prod".equalsIgnoreCase(env) || "production".equalsIgnoreCase(env)) {
            environment.getPropertySources().addLast(new MapPropertySource("swaggerOffInProduction", Map.of(
                    "springdoc.api-docs.enabled", "false",
                    "springdoc.swagger-ui.enabled", "false")));
        }
    }
}
