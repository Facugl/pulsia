package com.pulsia.crud;

import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StudyIntegrationTest extends IntegrationTest {

    @Test
    void fullCrud() throws Exception {
        String token = register("ana@test.com");

        String created = mvc.perform(auth(post("/api/studies"), token).content(toJson(Map.of(
                        "date", "2026-12-17", "time", "08:30", "name", "Análisis de sangre", "notes", "En ayunas"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Análisis de sangre"))
                .andExpect(jsonPath("$.notes").value("En ayunas"))
                .andReturn().getResponse().getContentAsString();
        long id = read(created).get("id").asLong();

        mvc.perform(auth(put("/api/studies/" + id), token).content(toJson(Map.of(
                        "date", "2026-12-18", "time", "09:00", "name", "Ecografía", "notes", ""))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-12-18"))
                .andExpect(jsonPath("$.notes").doesNotExist());

        mvc.perform(auth(patch("/api/studies/" + id + "/completed"), token).content("{\"completed\":true}"))
                .andExpect(jsonPath("$.completed").value(true));

        mvc.perform(auth(get("/api/studies?from=2026-12-14&to=2026-12-20"), token))
                .andExpect(jsonPath("$", hasSize(1)));

        mvc.perform(auth(delete("/api/studies/" + id), token)).andExpect(status().isNoContent());
        mvc.perform(auth(delete("/api/studies/" + id), token)).andExpect(status().isNotFound());
    }

    @Test
    void timeIsRequired() throws Exception {
        String token = register("ana@test.com");
        mvc.perform(auth(post("/api/studies"), token).content(toJson(Map.of("date", "2026-12-17", "name", "Rx"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.time").exists());
    }
}
