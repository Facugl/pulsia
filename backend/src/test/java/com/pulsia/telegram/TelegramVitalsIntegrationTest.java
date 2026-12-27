package com.pulsia.telegram;

import com.pulsia.reminder.ReminderService;
import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** Registrar mediciones escribiéndole al bot y recordatorios diarios de medición. Reloj: 16/12/2026 07:00. */
class TelegramVitalsIntegrationTest extends IntegrationTest {

    private static final long CHAT = 555L;

    @Autowired TelegramUpdateHandler handler;
    @Autowired ReminderService reminders;

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        when(telegram.isEnabled()).thenReturn(true);
        token = register("ana@test.com");
        jdbc.update("update users set telegram_chat_id = ? where email = 'ana@test.com'", CHAT);
    }

    private void write(long chatId, String text) throws Exception {
        handler.handle(read(toJson(Map.of("update_id", 1,
                "message", Map.of("message_id", 10, "chat", Map.of("id", chatId), "text", text)))));
    }

    @Test
    void pressureWrittenToTheBotIsSaved() throws Exception {
        write(CHAT, "118/92 en reposo");

        verify(telegram).sendMessage(eq(CHAT), contains("Registré tu presión: 118/92 mmHg (hoy 07:00)"));
        Map<String, Object> row = jdbc.queryForMap("select systolic, diastolic, measured_at, notes from blood_pressure_readings");
        assertThat(((Number) row.get("systolic")).intValue()).isEqualTo(118);
        assertThat(row.get("notes")).isEqualTo("en reposo");
        assertThat(row.get("measured_at").toString()).startsWith("2026-12-16 07:00");
    }

    @Test
    void glucoseWithMomentIsSaved() throws Exception {
        write(CHAT, "95 ayunas");
        verify(telegram).sendMessage(eq(CHAT), contains("Registré tu glucosa: 95 mg/dL en ayunas"));
        assertThat(jdbc.queryForObject("select moment from glucose_readings", String.class)).isEqualTo("FASTING");
    }

    @Test
    void invalidValuesUnknownTextAndUnlinkedChats() throws Exception {
        write(CHAT, "80/120");
        verify(telegram).sendMessage(eq(CHAT), contains("No la registré"));
        write(CHAT, "hola, ¿cómo andás?");
        verify(telegram).sendMessage(eq(CHAT), contains("No entendí"));
        write(CHAT, "/ayuda");
        verify(telegram, times(2)).sendMessage(eq(CHAT), contains("Presión: 120/80"));

        write(999L, "120/80");
        verify(telegram).sendMessage(eq(999L), contains("/start"));
        assertThat(jdbc.queryForObject("select count(*) from blood_pressure_readings", Integer.class)).isZero();
    }

    @Test
    void dailyMeasurementRemindersOnlyWhenNotMeasuredYet() throws Exception {
        mvc.perform(auth(put("/api/account/settings"), token).content(toJson(Map.of(
                "bpReminderTime", "08:00", "glucoseReminderTime", "08:00"))));
        // La glucosa ya se midió hoy (antes de la hora del recordatorio)
        write(CHAT, "92 ayunas");
        reset(telegram);
        when(telegram.isEnabled()).thenReturn(true);

        assertThat(reminders.processDueReminders(LocalDateTime.of(2026, 12, 16, 7, 59))).isZero();
        assertThat(reminders.processDueReminders(LocalDateTime.of(2026, 12, 16, 8, 0))).isEqualTo(1);
        verify(telegram).sendMessage(eq(CHAT), contains("tomarte la presión"), eq(List.of()));
        // No se repite
        assertThat(reminders.processDueReminders(LocalDateTime.of(2026, 12, 16, 8, 5))).isZero();

        // Al día siguiente ya midió la presión a las 7: solo le recuerda la glucosa
        clock.set(LocalDateTime.of(2026, 12, 17, 7, 0));
        write(CHAT, "120/80");
        assertThat(reminders.processDueReminders(LocalDateTime.of(2026, 12, 17, 8, 0))).isEqualTo(1);
        verify(telegram).sendMessage(eq(CHAT), contains("medirte la glucosa"), eq(List.of()));
    }
}
