package com.pulsia.crud;

import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DietCopyWeekIntegrationTest extends IntegrationTest {

    @Test
    void copiesSameWeekdaysUncompletedWithoutDuplicates() throws Exception {
        String token = register("ana@test.com");
        String other = register("beto@test.com");
        // Semana 14–20/12: lunes y viernes
        String body = mvc.perform(auth(post("/api/diet"), token).content(toJson(Map.of(
                        "date", "2026-12-14", "mealType", "BREAKFAST", "description", "Avena"))))
                .andReturn().getResponse().getContentAsString();
        mvc.perform(auth(patch("/api/diet/" + read(body).get("id").asLong() + "/completed"), token)
                .content("{\"completed\":true}"));
        mvc.perform(auth(post("/api/diet"), token).content(toJson(Map.of(
                "date", "2026-12-18", "mealType", "DINNER", "description", "Pollo con verduras"))));
        mvc.perform(auth(post("/api/diet"), other).content(toJson(Map.of(
                "date", "2026-12-15", "mealType", "LUNCH", "description", "De otra persona"))));

        mvc.perform(auth(post("/api/diet/copy-week"), token).content(toJson(Map.of(
                        "from", "2026-12-16", "to", "2026-12-23"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.copied").value(2))
                .andExpect(jsonPath("$.skipped").value(0));

        mvc.perform(auth(get("/api/diet?from=2026-12-21&to=2026-12-27"), token))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].date").value("2026-12-21"))
                .andExpect(jsonPath("$[0].completed").value(false))
                .andExpect(jsonPath("$[1].date").value("2026-12-25"));

        // Repetir no duplica
        mvc.perform(auth(post("/api/diet/copy-week"), token).content(toJson(Map.of(
                        "from", "2026-12-14", "to", "2026-12-21"))))
                .andExpect(jsonPath("$.copied").value(0))
                .andExpect(jsonPath("$.skipped").value(2));

        mvc.perform(auth(post("/api/diet/copy-week"), token).content(toJson(Map.of(
                        "from", "2026-12-14", "to", "2026-12-20"))))
                .andExpect(status().isBadRequest());
    }
}
