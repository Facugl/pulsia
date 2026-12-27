package com.pulsia.account;

import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AccountIntegrationTest extends IntegrationTest {

    @Test
    void updateProfileAndSettings() throws Exception {
        String token = register("ana@test.com");

        mvc.perform(auth(put("/api/account/profile"), token).content(toJson(Map.of("name", "  Ana María "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ana María"));

        mvc.perform(auth(put("/api/account/settings"), token).content(toJson(Map.of(
                        "bpReminderTime", "08:00", "glucoseReminderTime", "07:30",
                        "targetSystolic", 130, "targetDiastolic", 80,
                        "targetGlucoseFasting", 110, "targetGlucoseAfterMeal", 160))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settings.bpReminderTime").value("08:00:00"))
                .andExpect(jsonPath("$.settings.targetSystolic").value(130))
                .andExpect(jsonPath("$.settings.targetGlucoseAfterMeal").value(160));

        // /me devuelve lo guardado
        mvc.perform(auth(get("/api/auth/me"), token))
                .andExpect(jsonPath("$.settings.glucoseReminderTime").value("07:30:00"))
                .andExpect(jsonPath("$.settings.targetDiastolic").value(80));

        // Enviar todo vacío desactiva recordatorios y objetivos
        mvc.perform(auth(put("/api/account/settings"), token).content("{}"))
                .andExpect(jsonPath("$.settings.bpReminderTime").doesNotExist())
                .andExpect(jsonPath("$.settings.targetSystolic").doesNotExist());
    }

    @Test
    void settingsValidation() throws Exception {
        String token = register("ana@test.com");
        // Objetivo de presión incompleto
        mvc.perform(auth(put("/api/account/settings"), token).content(toJson(Map.of("targetSystolic", 130))))
                .andExpect(status().isBadRequest());
        // Máxima menor que mínima
        mvc.perform(auth(put("/api/account/settings"), token).content(toJson(Map.of(
                        "targetSystolic", 90, "targetDiastolic", 100))))
                .andExpect(status().isBadRequest());
        // Fuera de rango
        mvc.perform(auth(put("/api/account/settings"), token).content(toJson(Map.of("targetGlucoseFasting", 20))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.targetGlucoseFasting").exists());
    }

    @Test
    void changingPasswordInvalidatesOtherSessions() throws Exception {
        String oldToken = register("ana@test.com");
        clock.advanceSeconds(5);

        mvc.perform(auth(put("/api/account/password"), oldToken).content(toJson(Map.of(
                        "currentPassword", "incorrecta", "newPassword", "nuevaClave123"))))
                .andExpect(status().isBadRequest());

        String body = mvc.perform(auth(put("/api/account/password"), oldToken).content(toJson(Map.of(
                        "currentPassword", "password123", "newPassword", "nuevaClave123"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String newToken = read(body).get("token").asText();

        mvc.perform(auth(get("/api/auth/me"), oldToken)).andExpect(status().isUnauthorized());
        mvc.perform(auth(get("/api/auth/me"), newToken)).andExpect(status().isOk());

        mvc.perform(post("/api/auth/login").contentType("application/json").content(toJson(Map.of(
                        "email", "ana@test.com", "password", "password123"))))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType("application/json").content(toJson(Map.of(
                        "email", "ana@test.com", "password", "nuevaClave123"))))
                .andExpect(status().isOk());
    }

    @Test
    void deleteAccountRemovesAllData() throws Exception {
        String token = register("ana@test.com");
        String beto = register("beto@test.com");
        mvc.perform(auth(post("/api/vitals/glucose"), token).content(toJson(Map.of(
                "value", 95, "measuredAt", "2026-12-16T06:30"))));
        Map<String, Object> diet = new HashMap<>(Map.of("date", "2026-12-16", "mealType", "LUNCH", "description", "Ensalada"));
        mvc.perform(auth(post("/api/diet"), token).content(toJson(diet)));

        mvc.perform(auth(post("/api/account/delete"), token).content(toJson(Map.of("password", "mal"))))
                .andExpect(status().isBadRequest());
        mvc.perform(auth(post("/api/account/delete"), token).content(toJson(Map.of("password", "password123"))))
                .andExpect(status().isNoContent());

        mvc.perform(auth(get("/api/auth/me"), token)).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("select count(*) from users", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from glucose_readings", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from diet_entries", Integer.class)).isZero();
        // La otra cuenta sigue funcionando
        mvc.perform(auth(get("/api/auth/me"), beto)).andExpect(status().isOk());
    }
}
