package com.pulsia.crud;

import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DietIntegrationTest extends IntegrationTest {

    @Test
    void fullCrudAndCompletedFlag() throws Exception {
        String token = register("ana@test.com");

        String created = mvc.perform(auth(post("/api/diet"), token).content(toJson(Map.of(
                        "date", "2026-12-16", "mealType", "BREAKFAST", "description", "Avena con banana"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.completed").value(false))
                .andReturn().getResponse().getContentAsString();
        long id = read(created).get("id").asLong();

        mvc.perform(auth(put("/api/diet/" + id), token).content(toJson(Map.of(
                        "date", "2026-12-16", "mealType", "BREAKFAST", "description", "Avena con frutillas"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Avena con frutillas"));

        mvc.perform(auth(patch("/api/diet/" + id + "/completed"), token).content("{\"completed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true));

        mvc.perform(auth(get("/api/diet?from=2026-12-14&to=2026-12-20"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].completed").value(true));

        mvc.perform(auth(delete("/api/diet/" + id), token)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/diet?from=2026-12-14&to=2026-12-20"), token))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void mealsComeInTheOrderOfTheDayNotAlphabetically() throws Exception {
        String token = register("ana@test.com");
        for (String meal : new String[]{"DINNER", "SNACK", "BREAKFAST", "LUNCH"}) {
            mvc.perform(auth(post("/api/diet"), token).content(toJson(Map.of(
                    "date", "2026-12-16", "mealType", meal, "description", meal)))).andExpect(status().isCreated());
        }
        mvc.perform(auth(get("/api/diet?from=2026-12-16&to=2026-12-16"), token))
                .andExpect(jsonPath("$[0].mealType").value("BREAKFAST"))
                .andExpect(jsonPath("$[1].mealType").value("LUNCH"))
                .andExpect(jsonPath("$[2].mealType").value("SNACK"))
                .andExpect(jsonPath("$[3].mealType").value("DINNER"));
        mvc.perform(auth(get("/api/week?date=2026-12-16"), token))
                .andExpect(jsonPath("$.days[2].diet[0].mealType").value("BREAKFAST"))
                .andExpect(jsonPath("$.days[2].diet[3].mealType").value("DINNER"));
    }

    @Test
    void usersCannotSeeOrModifyEachOthersData() throws Exception {
        String ana = register("ana@test.com");
        String beto = register("beto@test.com");

        String created = mvc.perform(auth(post("/api/diet"), ana).content(toJson(Map.of(
                        "date", "2026-12-16", "mealType", "LUNCH", "description", "Ensalada"))))
                .andReturn().getResponse().getContentAsString();
        long id = read(created).get("id").asLong();

        mvc.perform(auth(get("/api/diet?from=2026-12-14&to=2026-12-20"), beto))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(auth(patch("/api/diet/" + id + "/completed"), beto).content("{\"completed\":true}"))
                .andExpect(status().isNotFound());
        mvc.perform(auth(delete("/api/diet/" + id), beto)).andExpect(status().isNotFound());
    }

    @Test
    void invalidMealTypeIsRejected() throws Exception {
        String token = register("ana@test.com");
        mvc.perform(auth(post("/api/diet"), token).content(toJson(Map.of(
                        "date", "2026-12-16", "description", "Sin tipo"))))
                .andExpect(status().isBadRequest());
    }
}
