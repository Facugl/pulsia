package com.pulsia.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsia.security.LoginAttemptService;
import com.pulsia.telegram.TelegramClient;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base de los tests de integración: Postgres real en Docker (Testcontainers), Flyway aplicado,
 * reloj fijo controlable y la API de Telegram mockeada.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IntegrationTest.TestClockConfig.class)
public abstract class IntegrationTest {

    public static final ZoneId ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
    /** Miércoles 16/12/2026 07:00 — semana del lunes 14 al domingo 20. */
    public static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 16, 7, 0);

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        // Un único contenedor para toda la suite (el contexto de Spring se cachea entre clases)
        POSTGRES.start();
    }

    @TestConfiguration
    static class TestClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(ZONE, NOW);
        }
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected MutableClock clock;
    @Autowired protected LoginAttemptService loginAttempts;

    @MockitoBean
    protected TelegramClient telegram;

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("TRUNCATE users, telegram_link_codes RESTART IDENTITY CASCADE");
        clock.set(NOW);
        loginAttempts.clear();
    }

    /** Registra un usuario y devuelve su JWT. */
    protected String register(String email) throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", email, "password", "password123", "name", "Test " + email))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("token").asText();
    }

    protected Long userId(String email) {
        return jdbc.queryForObject("select id from users where email = ?", Long.class, email);
    }

    protected MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder req, String token) {
        return req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    protected String toJson(Object o) throws Exception {
        return json.writeValueAsString(o);
    }

    protected JsonNode read(String body) throws Exception {
        return json.readTree(body);
    }
}
