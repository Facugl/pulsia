package com.pulsia.medication;

import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdherenceIntegrationTest extends IntegrationTest {

    @Test
    void countsOnlyDosesWhoseTimeAlreadyPassed() throws Exception {
        clock.set(LocalDateTime.of(2026, 12, 16, 12, 0)); // miércoles al mediodía
        String token = register("ana@test.com");
        String body = mvc.perform(auth(post("/api/medications"), token).content(toJson(Map.of(
                        "name", "Siderblut", "dose", "1 comprimido", "times", List.of("08:00", "20:00"),
                        "startDate", "2026-12-14"))))
                .andReturn().getResponse().getContentAsString();
        long id = read(body).get("id").asLong();
        // Lunes: tomó las dos. Martes: solo la de la mañana. Miércoles: la de las 8.
        for (String[] d : new String[][]{{"2026-12-14", "08:00"}, {"2026-12-14", "20:00"},
                {"2026-12-15", "08:00"}, {"2026-12-16", "08:00"}}) {
            mvc.perform(auth(put("/api/medications/" + id + "/doses"), token).content(toJson(Map.of(
                    "date", d[0], "time", d[1], "taken", true))));
        }

        mvc.perform(auth(get("/api/medications/adherence?from=2026-12-13&to=2026-12-17"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].due").value(0))            // domingo 13: antes del inicio
                .andExpect(jsonPath("$[1].taken").value(2))
                .andExpect(jsonPath("$[1].due").value(2))
                .andExpect(jsonPath("$[2].taken").value(1))
                .andExpect(jsonPath("$[2].missed", hasSize(1)))
                .andExpect(jsonPath("$[2].missed[0].time").value("20:00:00"))
                .andExpect(jsonPath("$[3].due").value(1))            // hoy: la de las 20 todavía no
                .andExpect(jsonPath("$[3].taken").value(1))
                .andExpect(jsonPath("$[4].due").value(0));           // mañana

        mvc.perform(auth(get("/api/medications/adherence?from=2026-12-17&to=2026-12-13"), token))
                .andExpect(status().isBadRequest());
    }
}
