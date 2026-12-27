package com.pulsia.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import com.pulsia.common.BadRequestException;
import com.pulsia.reminder.ReminderActions;
import com.pulsia.user.User;
import com.pulsia.user.UserRepository;
import com.pulsia.vitals.GlucoseMoment;
import com.pulsia.vitals.VitalsDtos.BloodPressureRequest;
import com.pulsia.vitals.VitalsDtos.GlucoseRequest;
import com.pulsia.vitals.VitalsMessageParser;
import com.pulsia.vitals.VitalsMessageParser.Glucose;
import com.pulsia.vitals.VitalsMessageParser.Pressure;
import com.pulsia.vitals.VitalsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;

/** Procesa los updates que llegan de Telegram (por webhook o por polling). */
@Component
public class TelegramUpdateHandler {

    private static final Logger log = LoggerFactory.getLogger(TelegramUpdateHandler.class);

    private final TelegramClient telegram;
    private final TelegramLinkService linkService;
    private final ReminderActions actions;
    private final UserRepository users;
    private final VitalsService vitals;
    private final Clock clock;

    static final String HELP = """
            Podés registrar tus mediciones escribiéndome:
            • Presión: 120/80 (también «120/80 en reposo»)
            • Glucosa: 95 (mejor con el momento: «95 ayunas», «140 post comida», «110 antes de dormir»)

            Cuando tengas que tomar medicación o tengas un turno o estudio, te aviso por acá.""";

    private static final Map<GlucoseMoment, String> MOMENTS = Map.of(
            GlucoseMoment.FASTING, "en ayunas",
            GlucoseMoment.BEFORE_MEAL, "antes de comer",
            GlucoseMoment.AFTER_MEAL, "después de comer",
            GlucoseMoment.BEDTIME, "antes de dormir",
            GlucoseMoment.OTHER, "");
    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    public TelegramUpdateHandler(TelegramClient telegram, TelegramLinkService linkService,
                                 ReminderActions actions, UserRepository users, VitalsService vitals, Clock clock) {
        this.telegram = telegram;
        this.linkService = linkService;
        this.actions = actions;
        this.users = users;
        this.vitals = vitals;
        this.clock = clock;
    }

    public void handle(JsonNode update) {
        try {
            if (update.hasNonNull("callback_query")) {
                handleCallback(update.get("callback_query"));
            } else if (update.hasNonNull("message")) {
                handleMessage(update.get("message"));
            }
        } catch (Exception e) {
            log.error("Error procesando update de Telegram {}", update.path("update_id").asLong(), e);
        }
    }

    private void handleMessage(JsonNode message) {
        long chatId = message.path("chat").path("id").asLong();
        String text = message.path("text").asText("").trim();
        if (text.startsWith("/start") || text.startsWith("/vincular")) {
            String code = linkService.createCode(chatId);
            telegram.sendMessage(chatId, """
                    👋 ¡Hola! Soy Pulsito, el asistente de Pulsia.

                    Tu código de vinculación es:
                    %s

                    Pegalo en la app (sección Telegram) para recibir tus recordatorios acá. Vence en 15 minutos."""
                    .formatted(code));
        } else {
            Optional<User> user = users.findByTelegramChatId(chatId);
            if (user.isEmpty()) {
                telegram.sendMessage(chatId, "Escribí /start para obtener tu código de vinculación.");
            } else if (text.startsWith("/ayuda") || text.startsWith("/help")) {
                telegram.sendMessage(chatId, HELP);
            } else {
                telegram.sendMessage(chatId, registerReading(user.get().getId(), text));
            }
        }
    }

    /** Intenta registrar una medición escrita por el usuario y devuelve la respuesta del bot. */
    private String registerReading(Long userId, String text) {
        var parsed = VitalsMessageParser.parse(text);
        if (parsed.isEmpty()) {
            return "No entendí el mensaje 🤔\n\n" + HELP;
        }
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES);
        String when = " (hoy " + HHMM.format(now) + ")";
        try {
            if (parsed.get() instanceof Pressure p) {
                vitals.createPressure(userId, new BloodPressureRequest(p.systolic(), p.diastolic(), now, p.notes()));
                return "✅ Registré tu presión: " + p.systolic() + "/" + p.diastolic() + " mmHg" + when
                        + (p.notes() != null ? "\n📝 " + p.notes() : "");
            }
            Glucose g = (Glucose) parsed.get();
            vitals.createGlucose(userId, new GlucoseRequest(g.value(), now, g.moment(), g.notes()));
            String moment = g.moment() != null ? " " + MOMENTS.get(g.moment()) : "";
            return "✅ Registré tu glucosa: " + g.value() + " mg/dL" + moment + when
                    + (g.notes() != null ? "\n📝 " + g.notes() : "")
                    + (g.moment() == null ? "\n\nTip: agregá el momento del día, por ejemplo «95 ayunas»." : "");
        } catch (BadRequestException e) {
            return "⚠️ No la registré: " + e.getMessage();
        }
    }

    private void handleCallback(JsonNode cb) {
        String callbackId = cb.path("id").asText();
        long chatId = cb.path("message").path("chat").path("id").asLong(cb.path("from").path("id").asLong());
        long messageId = cb.path("message").path("message_id").asLong();
        String originalText = cb.path("message").path("text").asText("");
        String data = cb.path("data").asText("");

        var user = users.findByTelegramChatId(chatId);
        if (user.isEmpty()) {
            telegram.answerCallbackQuery(callbackId, "Este chat no está vinculado a ninguna cuenta");
            return;
        }
        boolean ok = actions.markDone(user.get().getId(), data);
        telegram.answerCallbackQuery(callbackId, ok ? "¡Registrado! ✅" : "No se pudo registrar");
        if (ok && messageId > 0) {
            telegram.editMessageText(chatId, messageId, originalText + "\n\n✅ Hecho");
        }
    }
}
