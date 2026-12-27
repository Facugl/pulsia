package com.pulsia.medication;

import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MedicationIntegrationTest extends IntegrationTest {

    private long createSiderblut(String token) throws Exception {
        String body = mvc.perform(auth(post("/api/medications"), token).content(toJson(Map.of(
                        "name", "Siderblut", "dose", "1 comprimido", "times", List.of("20:00", "08:00"),
                        "startDate", "2026-12-15"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.times", contains("08:00:00", "20:00:00")))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString();
        return read(body).get("id").asLong();
    }

    @Test
    void crudAndDoseTracking() throws Exception {
        String token = register("ana@test.com");
        long id = createSiderblut(token);

        mvc.perform(auth(get("/api/medications"), token)).andExpect(jsonPath("$", hasSize(1)));

        mvc.perform(auth(put("/api/medications/" + id + "/doses"), token).content(toJson(Map.of(
                        "date", "2026-12-16", "time", "08:00", "taken", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taken").value(true))
                .andExpect(jsonPath("$.takenAt").exists());

        // La semana muestra 2 tomas por día desde el martes 15 (lunes 14 no corresponde)
        mvc.perform(auth(get("/api/week?date=2026-12-16"), token))
                .andExpect(jsonPath("$.days[0].medications", hasSize(0)))
                .andExpect(jsonPath("$.days[1].medications", hasSize(2)))
                .andExpect(jsonPath("$.days[2].medications[0].time").value("08:00:00"))
                .andExpect(jsonPath("$.days[2].medications[0].taken").value(true))
                .andExpect(jsonPath("$.days[2].medications[1].taken").value(false));

        // Desmarcar
        mvc.perform(auth(put("/api/medications/" + id + "/doses"), token).content(toJson(Map.of(
                        "date", "2026-12-16", "time", "08:00", "taken", false))))
                .andExpect(jsonPath("$.taken").value(false))
                .andExpect(jsonPath("$.takenAt").doesNotExist());

        // Editar: una sola toma diaria y fin de tratamiento el jueves
        mvc.perform(auth(put("/api/medications/" + id), token).content(toJson(Map.of(
                        "name", "Siderblut", "dose", "2 comprimidos", "times", List.of("09:00"),
                        "startDate", "2026-12-15", "endDate", "2026-12-17"))))
                .andExpect(jsonPath("$.times", contains("09:00:00")));
        mvc.perform(auth(get("/api/week?date=2026-12-16"), token))
                .andExpect(jsonPath("$.days[3].medications", hasSize(1)))
                .andExpect(jsonPath("$.days[4].medications", hasSize(0)));

        mvc.perform(auth(delete("/api/medications/" + id), token)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/medications"), token)).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void doseForUnknownTimeOrDateIsRejected() throws Exception {
        String token = register("ana@test.com");
        long id = createSiderblut(token);

        mvc.perform(auth(put("/api/medications/" + id + "/doses"), token).content(toJson(Map.of(
                        "date", "2026-12-16", "time", "13:00", "taken", true))))
                .andExpect(status().isBadRequest());
        mvc.perform(auth(put("/api/medications/" + id + "/doses"), token).content(toJson(Map.of(
                        "date", "2026-12-14", "time", "08:00", "taken", true))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void requiresAtLeastOneTimeAndValidDates() throws Exception {
        String token = register("ana@test.com");
        mvc.perform(auth(post("/api/medications"), token).content(toJson(Map.of(
                        "name", "Ibuprofeno", "dose", "400mg", "times", List.of()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.times").exists());
        mvc.perform(auth(post("/api/medications"), token).content(toJson(Map.of(
                        "name", "Ibuprofeno", "dose", "400mg", "times", List.of("08:00"),
                        "startDate", "2026-12-20", "endDate", "2026-12-10"))))
                .andExpect(status().isBadRequest());
    }
}
