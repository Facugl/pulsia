package com.pulsia.crud;

import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AppointmentIntegrationTest extends IntegrationTest {

    @Test
    void fullCrud() throws Exception {
        String token = register("ana@test.com");

        String created = mvc.perform(auth(post("/api/appointments"), token).content(toJson(Map.of(
                        "date", "2026-12-18", "time", "10:00", "doctor", "Dra. Pérez",
                        "specialty", "Cardiología", "location", "Av. Belgrano 123"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.specialty").value("Cardiología"))
                .andReturn().getResponse().getContentAsString();
        long id = read(created).get("id").asLong();

        mvc.perform(auth(put("/api/appointments/" + id), token).content(toJson(Map.of(
                        "date", "2026-12-18", "time", "11:15", "doctor", "Dra. Pérez", "specialty", "Cardiología"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.location").doesNotExist());

        mvc.perform(auth(get("/api/appointments?from=2026-12-14&to=2026-12-20"), token))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].time").value("11:15:00"));

        mvc.perform(auth(delete("/api/appointments/" + id), token)).andExpect(status().isNoContent());
    }

    @Test
    void otherUserGets404() throws Exception {
        String ana = register("ana@test.com");
        String beto = register("beto@test.com");
        String created = mvc.perform(auth(post("/api/appointments"), ana).content(toJson(Map.of(
                        "date", "2026-12-18", "time", "10:00", "doctor", "Dr. X"))))
                .andReturn().getResponse().getContentAsString();
        long id = read(created).get("id").asLong();

        mvc.perform(auth(put("/api/appointments/" + id), beto).content(toJson(Map.of(
                        "date", "2026-12-18", "time", "10:00", "doctor", "Hackeado"))))
                .andExpect(status().isNotFound());
    }
}
