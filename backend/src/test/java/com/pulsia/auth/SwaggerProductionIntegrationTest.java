package com.pulsia.auth;

import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Con APP_ENV=prod, Swagger no se publica (pero la app sigue arrancando y respondiendo). */
@TestPropertySource(properties = "app.env=prod")
class SwaggerProductionIntegrationTest extends IntegrationTest {

    @Test
    void swaggerIsOffInProduction() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
        mvc.perform(get("/swagger-ui.html")).andExpect(status().isNotFound());
    }

    @Test
    void healthStillWorksInProduction() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
