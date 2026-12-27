package com.pulsia.week;

import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WeekIntegrationTest extends IntegrationTest {

    @Test
    void weekGoesFromMondayToSundayAndMarksToday() throws Exception {
        String token = register("ana@test.com");
        mvc.perform(auth(get("/api/week"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weekStart").value("2026-12-14"))
                .andExpect(jsonPath("$.weekEnd").value("2026-12-20"))
                .andExpect(jsonPath("$.days", hasSize(7)))
                .andExpect(jsonPath("$.days[0].dayOfWeek").value("MONDAY"))
                .andExpect(jsonPath("$.days[6].dayOfWeek").value("SUNDAY"))
                .andExpect(jsonPath("$.days[2].today").value(true))
                .andExpect(jsonPath("$.days[3].today").value(false));

        // Cualquier día de otra semana devuelve esa semana
        mvc.perform(auth(get("/api/week?date=2026-12-27"), token))
                .andExpect(jsonPath("$.weekStart").value("2026-12-21"))
                .andExpect(jsonPath("$.days[0].today").value(false));
    }

    @Test
    void weekGroupsEntriesByDay() throws Exception {
        String token = register("ana@test.com");
        mvc.perform(auth(post("/api/diet"), token).content(toJson(Map.of(
                "date", "2026-12-18", "mealType", "DINNER", "description", "Pollo con verduras"))));
        mvc.perform(auth(post("/api/diet"), token).content(toJson(Map.of(
                "date", "2026-12-18", "mealType", "BREAKFAST", "description", "Yogur"))));
        mvc.perform(auth(post("/api/studies"), token).content(toJson(Map.of(
                "date", "2026-12-19", "time", "08:00", "name", "Ecografía"))));
        mvc.perform(auth(post("/api/diet"), token).content(toJson(Map.of(
                "date", "2026-12-25", "mealType", "LUNCH", "description", "Fuera de la semana"))));

        mvc.perform(auth(get("/api/week"), token))
                .andExpect(jsonPath("$.days[4].diet", hasSize(2)))
                .andExpect(jsonPath("$.days[4].diet[0].mealType").value("BREAKFAST"))
                .andExpect(jsonPath("$.days[4].diet[1].mealType").value("DINNER"))
                .andExpect(jsonPath("$.days[5].studies", hasSize(1)))
                .andExpect(jsonPath("$.days[6].diet", hasSize(0)));
    }

    @Test
    void dashboardSummarizesTodayAndUpcoming() throws Exception {
        clock.set(LocalDateTime.of(2026, 12, 16, 12, 0));
        String token = register("ana@test.com");
        mvc.perform(auth(post("/api/medications"), token).content(toJson(Map.of(
                "name", "Siderblut", "dose", "1 comprimido", "times", List.of("08:00", "20:00"),
                "startDate", "2026-12-01"))));
        // Turno de hoy que ya pasó, uno de hoy a la tarde y uno del viernes
        mvc.perform(auth(post("/api/appointments"), token).content(toJson(Map.of(
                "date", "2026-12-16", "time", "09:00", "doctor", "Pasado"))));
        mvc.perform(auth(post("/api/appointments"), token).content(toJson(Map.of(
                "date", "2026-12-16", "time", "17:00", "doctor", "Dra. Tarde"))));
        mvc.perform(auth(post("/api/appointments"), token).content(toJson(Map.of(
                "date", "2026-12-18", "time", "10:00", "doctor", "Dr. Viernes"))));
        mvc.perform(auth(post("/api/studies"), token).content(toJson(Map.of(
                "date", "2026-12-15", "time", "08:00", "name", "Estudio de ayer"))));
        mvc.perform(auth(post("/api/studies"), token).content(toJson(Map.of(
                "date", "2026-12-19", "time", "08:00", "name", "Ecografía"))));

        mvc.perform(auth(get("/api/dashboard"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.today").value("2026-12-16"))
                .andExpect(jsonPath("$.todayView.medications", hasSize(2)))
                .andExpect(jsonPath("$.dosesTotal").value(2))
                .andExpect(jsonPath("$.dosesTaken").value(0))
                .andExpect(jsonPath("$.upcomingAppointments", hasSize(2)))
                .andExpect(jsonPath("$.upcomingAppointments[0].doctor").value("Dra. Tarde"))
                .andExpect(jsonPath("$.pendingStudies", hasSize(1)))
                .andExpect(jsonPath("$.pendingStudies[0].name").value("Ecografía"))
                .andExpect(jsonPath("$.telegramLinked").value(false));
    }
}
