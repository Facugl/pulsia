package com.pulsia.vitals;

import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Reloj de los tests: miércoles 16/12/2026 07:00. */
class VitalsIntegrationTest extends IntegrationTest {

    private Map<String, Object> bp(int sys, int dia, String at) {
        return Map.of("systolic", sys, "diastolic", dia, "measuredAt", at);
    }

    @Test
    void bloodPressureCrud() throws Exception {
        String token = register("ana@test.com");

        String created = mvc.perform(auth(post("/api/vitals/blood-pressure"), token).content(toJson(Map.of(
                        "systolic", 118, "diastolic", 92, "measuredAt", "2026-12-16T06:45", "notes", "en reposo"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.systolic").value(118))
                .andExpect(jsonPath("$.diastolic").value(92))
                .andExpect(jsonPath("$.measuredAt").value("2026-12-16T06:45:00"))
                .andExpect(jsonPath("$.notes").value("en reposo"))
                .andReturn().getResponse().getContentAsString();
        long id = read(created).get("id").asLong();

        mvc.perform(auth(put("/api/vitals/blood-pressure/" + id), token).content(toJson(Map.of(
                        "systolic", 125, "diastolic", 85, "measuredAt", "2026-12-15T20:10", "notes", " "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.systolic").value(125))
                .andExpect(jsonPath("$.measuredAt").value("2026-12-15T20:10:00"))
                .andExpect(jsonPath("$.notes").doesNotExist());

        mvc.perform(auth(get("/api/vitals/blood-pressure"), token)).andExpect(jsonPath("$", hasSize(1)));

        mvc.perform(auth(delete("/api/vitals/blood-pressure/" + id), token)).andExpect(status().isNoContent());
        mvc.perform(auth(delete("/api/vitals/blood-pressure/" + id), token)).andExpect(status().isNotFound());
    }

    @Test
    void historyCoversMoreThanOneWeekNewestFirstAndFiltersByRange() throws Exception {
        String token = register("ana@test.com");
        for (String at : new String[]{"2026-11-20T08:00", "2026-12-01T08:00", "2026-12-16T06:00", "2026-12-10T21:30"}) {
            mvc.perform(auth(post("/api/vitals/blood-pressure"), token).content(toJson(bp(120, 80, at))))
                    .andExpect(status().isCreated());
        }

        // Por defecto: últimos 30 días (17/11 al 16/12) → las 4, la más reciente primero
        mvc.perform(auth(get("/api/vitals/blood-pressure"), token))
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].measuredAt").value("2026-12-16T06:00:00"))
                .andExpect(jsonPath("$[1].measuredAt").value("2026-12-10T21:30:00"))
                .andExpect(jsonPath("$[3].measuredAt").value("2026-11-20T08:00:00"));

        // Rango explícito con fechas inclusivas
        mvc.perform(auth(get("/api/vitals/blood-pressure?from=2026-12-01&to=2026-12-10"), token))
                .andExpect(jsonPath("$", hasSize(2)));

        mvc.perform(auth(get("/api/vitals/blood-pressure?from=2026-12-10&to=2026-12-01"), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void bloodPressureValidation() throws Exception {
        String token = register("ana@test.com");

        mvc.perform(auth(post("/api/vitals/blood-pressure"), token).content(toJson(Map.of(
                        "systolic", 500, "measuredAt", "2026-12-16T06:00"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.systolic").exists())
                .andExpect(jsonPath("$.errors.diastolic").exists());

        // Sistólica menor que diastólica (valores invertidos)
        mvc.perform(auth(post("/api/vitals/blood-pressure"), token).content(toJson(bp(80, 120, "2026-12-16T06:00"))))
                .andExpect(status().isBadRequest());

        // Fecha futura (más allá de la tolerancia de 5 minutos)
        mvc.perform(auth(post("/api/vitals/blood-pressure"), token).content(toJson(bp(120, 80, "2026-12-16T09:00"))))
                .andExpect(status().isBadRequest());
        mvc.perform(auth(post("/api/vitals/blood-pressure"), token).content(toJson(bp(120, 80, "2026-12-16T07:03"))))
                .andExpect(status().isCreated());
    }

    @Test
    void glucoseCrudWithOptionalMoment() throws Exception {
        String token = register("ana@test.com");

        String created = mvc.perform(auth(post("/api/vitals/glucose"), token).content(toJson(Map.of(
                        "value", 98, "measuredAt", "2026-12-16T06:30", "moment", "FASTING"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.value").value(98))
                .andExpect(jsonPath("$.moment").value("FASTING"))
                .andReturn().getResponse().getContentAsString();
        long id = read(created).get("id").asLong();

        mvc.perform(auth(put("/api/vitals/glucose/" + id), token).content(toJson(Map.of(
                        "value", 145, "measuredAt", "2026-12-15T14:00", "notes", "después del almuerzo"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value(145))
                .andExpect(jsonPath("$.moment").doesNotExist())
                .andExpect(jsonPath("$.notes").value("después del almuerzo"));

        mvc.perform(auth(post("/api/vitals/glucose"), token).content(toJson(Map.of(
                        "value", 98, "measuredAt", "2026-12-16T06:30", "moment", "NO_EXISTE"))))
                .andExpect(status().isBadRequest());
        mvc.perform(auth(post("/api/vitals/glucose"), token).content(toJson(Map.of(
                        "value", 5, "measuredAt", "2026-12-16T06:30"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.value").exists());

        mvc.perform(auth(get("/api/vitals/glucose?from=2026-12-01&to=2026-12-31"), token))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(auth(delete("/api/vitals/glucose/" + id), token)).andExpect(status().isNoContent());
    }

    @Test
    void readingsAreIsolatedPerUser() throws Exception {
        String ana = register("ana@test.com");
        String beto = register("beto@test.com");

        String created = mvc.perform(auth(post("/api/vitals/glucose"), ana).content(toJson(Map.of(
                        "value", 110, "measuredAt", "2026-12-16T06:30"))))
                .andReturn().getResponse().getContentAsString();
        long id = read(created).get("id").asLong();

        mvc.perform(auth(get("/api/vitals/glucose"), beto)).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(auth(put("/api/vitals/glucose/" + id), beto).content(toJson(Map.of(
                        "value", 90, "measuredAt", "2026-12-16T06:30"))))
                .andExpect(status().isNotFound());
        mvc.perform(auth(delete("/api/vitals/glucose/" + id), beto)).andExpect(status().isNotFound());
    }

    @Test
    void dashboardShowsLatestReadings() throws Exception {
        String token = register("ana@test.com");

        mvc.perform(auth(get("/api/dashboard"), token))
                .andExpect(jsonPath("$.latestBloodPressure").doesNotExist())
                .andExpect(jsonPath("$.latestGlucose").doesNotExist());

        // Una medición vieja (fuera de la semana) igual cuenta como la última
        mvc.perform(auth(post("/api/vitals/glucose"), token).content(toJson(Map.of(
                "value", 101, "measuredAt", "2026-10-01T08:00", "moment", "FASTING"))));
        mvc.perform(auth(post("/api/vitals/blood-pressure"), token).content(toJson(bp(130, 85, "2026-12-15T22:00"))));
        mvc.perform(auth(post("/api/vitals/blood-pressure"), token).content(toJson(bp(118, 92, "2026-12-16T06:50"))));
        mvc.perform(auth(post("/api/vitals/blood-pressure"), token).content(toJson(bp(140, 90, "2026-12-14T09:00"))));

        mvc.perform(auth(get("/api/dashboard"), token))
                .andExpect(jsonPath("$.latestBloodPressure.systolic").value(118))
                .andExpect(jsonPath("$.latestBloodPressure.diastolic").value(92))
                .andExpect(jsonPath("$.latestBloodPressure.measuredAt").value("2026-12-16T06:50:00"))
                .andExpect(jsonPath("$.latestGlucose.value").value(101))
                .andExpect(jsonPath("$.latestGlucose.measuredAt").value("2026-10-01T08:00:00"));
    }
}
