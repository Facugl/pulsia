package com.pulsia.auth;

import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LoginRateLimitIntegrationTest extends IntegrationTest {

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("email", email, "password", password))));
    }

    @Test
    void locksAfterFiveFailuresAndUnlocksLater() throws Exception {
        register("ana@test.com");
        for (int i = 0; i < 5; i++) {
            login("ana@test.com", "incorrecta").andExpect(status().isUnauthorized());
        }
        // Bloqueado aunque la contraseña ahora sea la correcta
        login("ANA@test.com", "password123")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.detail").value(containsString("15 minutos")));

        // Otra cuenta no se ve afectada
        register("beto@test.com");
        login("beto@test.com", "password123").andExpect(status().isOk());

        clock.advanceMinutes(16);
        login("ana@test.com", "password123").andExpect(status().isOk());
    }

    @Test
    void successfulLoginResetsTheCounter() throws Exception {
        register("ana@test.com");
        for (int i = 0; i < 4; i++) login("ana@test.com", "incorrecta");
        login("ana@test.com", "password123").andExpect(status().isOk());
        for (int i = 0; i < 4; i++) login("ana@test.com", "incorrecta");
        login("ana@test.com", "password123").andExpect(status().isOk());
    }
}
