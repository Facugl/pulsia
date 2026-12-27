package com.pulsia.reminder;

import com.pulsia.support.IntegrationTest;
import com.pulsia.telegram.TelegramClient.InlineButton;
import com.pulsia.telegram.TelegramUpdateHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

class ReminderServiceIntegrationTest extends IntegrationTest {

    private static final long CHAT = 555L;

    @Autowired ReminderService reminders;
    @Autowired TelegramUpdateHandler handler;

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        when(telegram.isEnabled()).thenReturn(true);
        token = register("ana@test.com");
        jdbc.update("update users set telegram_chat_id = ? where email = 'ana@test.com'", CHAT);
    }

    private static LocalDateTime at(int hour, int minute) {
        return LocalDateTime.of(2026, 12, 16, hour, minute);
    }

    private long createMedication() throws Exception {
        String body = mvc.perform(auth(post("/api/medications"), token).content(toJson(Map.of(
                        "name", "Siderblut", "dose", "1 comprimido", "times", List.of("08:00", "20:00"),
                        "startDate", "2026-12-16"))))
                .andReturn().getResponse().getContentAsString();
        return read(body).get("id").asLong();
    }

    @Test
    void medicationReminderIsSentOnceAtScheduledTimeWithDoneButton() throws Exception {
        long medId = createMedication();

        assertThat(reminders.processDueReminders(at(7, 59))).isZero();
        assertThat(reminders.processDueReminders(at(8, 0))).isEqualTo(1);
        verify(telegram).sendMessage(eq(CHAT),
                eq("💊 Es hora de tomar Siderblut, 1 comprimido (08:00)"),
                eq(List.of(new InlineButton("✅ Hecho", "MED:" + medId + ":2026-12-16:08:00"))));

        // Minutos siguientes: no se duplica
        assertThat(reminders.processDueReminders(at(8, 1))).isZero();
        assertThat(reminders.processDueReminders(at(8, 14))).isZero();
        verify(telegram, times(1)).sendMessage(anyLong(), anyString(), anyList());

        Integer sentLogs = jdbc.queryForObject(
                "select count(*) from notification_logs where type='MEDICATION' and sent = true", Integer.class);
        assertThat(sentLogs).isEqualTo(1);
    }

    @Test
    void lateServerStillSendsWithinGracePeriodButNotAfter() throws Exception {
        createMedication();
        // Servidor "dormido" hasta las 08:10: todavía dentro de los 15 min de gracia
        assertThat(reminders.processDueReminders(at(8, 10))).isEqualTo(1);
        // 20:00 se perdió por completo (se despierta 20:16)
        assertThat(reminders.processDueReminders(at(20, 16))).isZero();
    }

    @Test
    void doseAlreadyTakenIsNotReminded() throws Exception {
        long medId = createMedication();
        mvc.perform(auth(put("/api/medications/" + medId + "/doses"), token).content(toJson(Map.of(
                "date", "2026-12-16", "time", "08:00", "taken", true))));

        assertThat(reminders.processDueReminders(at(8, 0))).isZero();
        verify(telegram, never()).sendMessage(anyLong(), anyString(), anyList());
    }

    @Test
    void appointmentAndStudyAreRemindedLeadMinutesBefore() throws Exception {
        mvc.perform(auth(post("/api/appointments"), token).content(toJson(Map.of(
                "date", "2026-12-16", "time", "10:00", "doctor", "Dra. Pérez",
                "specialty", "Cardiología", "location", "Av. Belgrano 123"))));
        mvc.perform(auth(post("/api/studies"), token).content(toJson(Map.of(
                "date", "2026-12-16", "time", "10:30", "name", "Análisis de sangre", "notes", "En ayunas"))));

        assertThat(reminders.processDueReminders(at(8, 59))).isZero();
        assertThat(reminders.processDueReminders(at(9, 0))).isEqualTo(1);
        verify(telegram).sendMessage(eq(CHAT),
                eq("🩺 Turno con Dra. Pérez (Cardiología) hoy a las 10:00\n📍 Av. Belgrano 123"), anyList());

        assertThat(reminders.processDueReminders(at(9, 30))).isEqualTo(1);
        verify(telegram).sendMessage(eq(CHAT),
                eq("🧪 Estudio: Análisis de sangre hoy a las 10:30\n📝 En ayunas"), anyList());

        assertThat(reminders.processDueReminders(at(9, 45))).isZero();
    }

    @Test
    void eventCreatedInsideLeadWindowIsRemindedImmediately() throws Exception {
        mvc.perform(auth(post("/api/studies"), token).content(toJson(Map.of(
                "date", "2026-12-16", "time", "09:30", "name", "Ecografía"))));
        assertThat(reminders.processDueReminders(at(9, 10))).isEqualTo(1);
    }

    @Test
    void completedItemsAndUnlinkedUsersAreSkipped() throws Exception {
        String body = mvc.perform(auth(post("/api/studies"), token).content(toJson(Map.of(
                        "date", "2026-12-16", "time", "10:00", "name", "Rx", "completed", true))))
                .andReturn().getResponse().getContentAsString();
        assertThat(read(body).get("completed").asBoolean()).isTrue();

        String beto = register("beto@test.com"); // sin Telegram
        mvc.perform(auth(post("/api/appointments"), beto).content(toJson(Map.of(
                "date", "2026-12-16", "time", "10:00", "doctor", "Dr. X"))));

        assertThat(reminders.processDueReminders(at(9, 0))).isZero();
        verify(telegram, never()).sendMessage(anyLong(), anyString(), anyList());
    }

    @Test
    void failedSendIsRetriedNextMinute() throws Exception {
        createMedication();
        doThrow(new IllegalStateException("Telegram caído"))
                .doNothing()
                .when(telegram).sendMessage(anyLong(), anyString(), anyList());

        assertThat(reminders.processDueReminders(at(8, 0))).isZero();
        assertThat(jdbc.queryForObject("select last_error from notification_logs", String.class))
                .contains("Telegram caído");

        assertThat(reminders.processDueReminders(at(8, 1))).isEqualTo(1);
        assertThat(jdbc.queryForObject("select attempts from notification_logs", Integer.class)).isEqualTo(2);
    }

    @Test
    void doneButtonMarksDoseAsTaken() throws Exception {
        long medId = createMedication();
        handler.handle(read("""
                {"update_id": 5, "callback_query": {"id": "cb1", "from": {"id": %d},
                 "data": "MED:%d:2026-12-16:08:00",
                 "message": {"message_id": 99, "chat": {"id": %d}, "text": "💊 Es hora de tomar Siderblut"}}}
                """.formatted(CHAT, medId, CHAT)));

        assertThat(jdbc.queryForObject("select taken from medication_logs where medication_id = ?", Boolean.class, medId))
                .isTrue();
        verify(telegram).answerCallbackQuery("cb1", "¡Registrado! ✅");
        verify(telegram).editMessageText(CHAT, 99L, "💊 Es hora de tomar Siderblut\n\n✅ Hecho");

        // Ya tomada: a las 08:00 no se recuerda
        assertThat(reminders.processDueReminders(at(8, 0))).isZero();
    }

    @Test
    void doneButtonFromAnotherUsersChatIsRejected() throws Exception {
        long medId = createMedication();
        register("beto@test.com");
        jdbc.update("update users set telegram_chat_id = 999 where email = 'beto@test.com'");

        handler.handle(read("""
                {"update_id": 6, "callback_query": {"id": "cb2", "from": {"id": 999},
                 "data": "MED:%d:2026-12-16:08:00",
                 "message": {"message_id": 100, "chat": {"id": 999}, "text": "x"}}}
                """.formatted(medId)));

        verify(telegram).answerCallbackQuery("cb2", "No se pudo registrar");
        assertThat(jdbc.queryForObject("select count(*) from medication_logs", Integer.class)).isZero();
    }
}
