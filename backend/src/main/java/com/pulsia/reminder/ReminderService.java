package com.pulsia.reminder;

import com.pulsia.appointment.DoctorAppointment;
import com.pulsia.appointment.DoctorAppointmentRepository;
import com.pulsia.config.AppProperties;
import com.pulsia.medication.Medication;
import com.pulsia.medication.MedicationLog;
import com.pulsia.medication.MedicationLogRepository;
import com.pulsia.medication.MedicationRepository;
import com.pulsia.study.MedicalStudy;
import com.pulsia.study.MedicalStudyRepository;
import com.pulsia.telegram.TelegramClient;
import com.pulsia.telegram.TelegramClient.InlineButton;
import com.pulsia.user.User;
import com.pulsia.user.UserRepository;
import com.pulsia.vitals.BloodPressureReadingRepository;
import com.pulsia.vitals.GlucoseReadingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Busca los recordatorios que corresponden "ahora" y los envía por Telegram.
 * <ul>
 *   <li>Medicación: a la hora exacta de cada toma (si todavía no se marcó como tomada).</li>
 *   <li>Estudios y turnos: {@code lead-minutes} antes (o apenas se cargan, si ya estamos dentro de ese margen).</li>
 *   <li>Mediciones: a la hora elegida por cada usuario, si ese día todavía no registró presión o glucosa.</li>
 * </ul>
 * Cada envío queda en notification_logs; si ya figura como enviado no se repite.
 */
@Service
public class ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);
    static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");
    private static final int MAX_ATTEMPTS = 5;

    private final UserRepository users;
    private final MedicationRepository medications;
    private final MedicationLogRepository medicationLogs;
    private final MedicalStudyRepository studies;
    private final DoctorAppointmentRepository appointments;
    private final NotificationLogRepository notifications;
    private final BloodPressureReadingRepository pressure;
    private final GlucoseReadingRepository glucose;
    private final TelegramClient telegram;
    private final Clock clock;
    private final int leadMinutes;
    private final int graceMinutes;

    public ReminderService(UserRepository users, MedicationRepository medications,
                           MedicationLogRepository medicationLogs, MedicalStudyRepository studies,
                           DoctorAppointmentRepository appointments, NotificationLogRepository notifications,
                           BloodPressureReadingRepository pressure, GlucoseReadingRepository glucose,
                           TelegramClient telegram, Clock clock, AppProperties props) {
        this.users = users;
        this.medications = medications;
        this.medicationLogs = medicationLogs;
        this.studies = studies;
        this.appointments = appointments;
        this.notifications = notifications;
        this.pressure = pressure;
        this.glucose = glucose;
        this.telegram = telegram;
        this.clock = clock;
        this.leadMinutes = props.reminders().leadMinutes();
        this.graceMinutes = props.reminders().graceMinutes();
    }

    record Due(Long userId, long chatId, NotificationType type, Long referenceId, LocalDateTime scheduledFor,
               String text, String callbackData) {}

    /** @return cantidad de mensajes enviados con éxito. */
    public int processDueReminders(LocalDateTime now) {
        if (!telegram.isEnabled()) return 0;
        List<User> linked = users.findByTelegramChatIdIsNotNull();
        Map<Long, Long> chatByUser = linked.stream()
                .collect(Collectors.toMap(User::getId, User::getTelegramChatId));
        if (chatByUser.isEmpty()) return 0;

        LocalDateTime windowStart = now.minusMinutes(graceMinutes);
        List<Due> due = new ArrayList<>();
        collectMedications(chatByUser, windowStart, now, due);
        collectStudies(chatByUser, windowStart, now, due);
        collectAppointments(chatByUser, windowStart, now, due);
        collectVitals(linked, windowStart, now, due);

        int sent = 0;
        for (Due d : due) {
            if (send(d)) sent++;
        }
        return sent;
    }

    private void collectMedications(Map<Long, Long> chatByUser, LocalDateTime from, LocalDateTime to, List<Due> out) {
        LocalDate firstDay = from.toLocalDate();
        LocalDate lastDay = to.toLocalDate();
        for (Medication m : medications.findActiveOverlapping(chatByUser.keySet(), firstDay, lastDay)) {
            for (LocalDate day = firstDay; !day.isAfter(lastDay); day = day.plusDays(1)) {
                if (!m.isScheduledOn(day)) continue;
                for (LocalTime t : m.getTimes()) {
                    LocalDateTime at = day.atTime(t);
                    if (!at.isAfter(from) || at.isAfter(to)) continue;
                    boolean taken = medicationLogs.findByMedicationIdAndDateAndScheduledTime(m.getId(), day, t)
                            .map(MedicationLog::isTaken).orElse(false);
                    if (taken) continue;
                    String text = "💊 Es hora de tomar " + m.getName() + ", " + m.getDose() + " (" + HHMM.format(t) + ")"
                            + (m.getNotes() != null ? "\n📝 " + m.getNotes() : "");
                    out.add(new Due(m.getUserId(), chatByUser.get(m.getUserId()), NotificationType.MEDICATION, m.getId(), at,
                            text, ReminderActions.medicationCallback(m.getId(), day, t)));
                }
            }
        }
    }

    private void collectStudies(Map<Long, Long> chatByUser, LocalDateTime from, LocalDateTime now, List<Due> out) {
        for (MedicalStudy s : studies.findByUserIdInAndDateBetweenAndCompletedFalse(
                chatByUser.keySet(), from.toLocalDate(), now.plusMinutes(leadMinutes).toLocalDate())) {
            LocalDateTime at = s.getDate().atTime(s.getTime());
            if (!isEventReminderDue(at, from, now)) continue;
            String text = "🧪 Estudio: " + s.getName() + " " + when(at, now)
                    + (s.getNotes() != null ? "\n📝 " + s.getNotes() : "");
            out.add(new Due(s.getUserId(), chatByUser.get(s.getUserId()), NotificationType.STUDY, s.getId(), at,
                    text, ReminderActions.simpleCallback(NotificationType.STUDY, s.getId())));
        }
    }

    private void collectAppointments(Map<Long, Long> chatByUser, LocalDateTime from, LocalDateTime now, List<Due> out) {
        for (DoctorAppointment a : appointments.findByUserIdInAndDateBetweenAndCompletedFalse(
                chatByUser.keySet(), from.toLocalDate(), now.plusMinutes(leadMinutes).toLocalDate())) {
            LocalDateTime at = a.getDate().atTime(a.getTime());
            if (!isEventReminderDue(at, from, now)) continue;
            String who = a.getDoctor() + (a.getSpecialty() != null ? " (" + a.getSpecialty() + ")" : "");
            String text = "🩺 Turno con " + who + " " + when(at, now)
                    + (a.getLocation() != null ? "\n📍 " + a.getLocation() : "")
                    + (a.getNotes() != null ? "\n📝 " + a.getNotes() : "");
            out.add(new Due(a.getUserId(), chatByUser.get(a.getUserId()), NotificationType.APPOINTMENT, a.getId(), at,
                    text, ReminderActions.simpleCallback(NotificationType.APPOINTMENT, a.getId())));
        }
    }

    private void collectVitals(List<User> linked, LocalDateTime from, LocalDateTime now, List<Due> out) {
        for (User u : linked) {
            if (u.getBpReminderTime() != null) {
                vitalsDue(u, u.getBpReminderTime(), from, now, NotificationType.VITALS_BP, out);
            }
            if (u.getGlucoseReminderTime() != null) {
                vitalsDue(u, u.getGlucoseReminderTime(), from, now, NotificationType.VITALS_GLUCOSE, out);
            }
        }
    }

    private void vitalsDue(User u, LocalTime time, LocalDateTime from, LocalDateTime now, NotificationType type,
                           List<Due> out) {
        for (LocalDate day = from.toLocalDate(); !day.isAfter(now.toLocalDate()); day = day.plusDays(1)) {
            LocalDateTime at = day.atTime(time);
            if (!at.isAfter(from) || at.isAfter(now)) continue;
            // Si ese día ya se midió (aunque sea antes de la hora del recordatorio), no se molesta
            LocalDateTime dayStart = day.atStartOfDay();
            boolean measured = type == NotificationType.VITALS_BP
                    ? pressure.existsByUserIdAndMeasuredAtBetween(u.getId(), dayStart, now)
                    : glucose.existsByUserIdAndMeasuredAtBetween(u.getId(), dayStart, now);
            if (measured) continue;
            String text = type == NotificationType.VITALS_BP
                    ? "🩺 Es hora de tomarte la presión.\nRespondeme con los valores y la registro, por ejemplo: 120/80"
                    : "🩸 Es hora de medirte la glucosa.\nRespondeme con el valor y la registro, por ejemplo: 95 ayunas";
            out.add(new Due(u.getId(), u.getTelegramChatId(), type, u.getId(), at, text, null));
        }
    }

    /** Se avisa desde (evento - lead) hasta que el evento quedó atrás por más del margen de gracia. */
    private boolean isEventReminderDue(LocalDateTime eventAt, LocalDateTime windowStart, LocalDateTime now) {
        return !eventAt.minusMinutes(leadMinutes).isAfter(now) && eventAt.isAfter(windowStart);
    }

    private static String when(LocalDateTime at, LocalDateTime now) {
        String hour = "a las " + HHMM.format(at);
        if (at.toLocalDate().equals(now.toLocalDate())) return "hoy " + hour;
        if (at.toLocalDate().equals(now.toLocalDate().plusDays(1))) return "mañana " + hour;
        return "el " + at.toLocalDate() + " " + hour;
    }

    private boolean send(Due d) {
        NotificationLog entry = notifications
                .findByTypeAndReferenceIdAndScheduledFor(d.type(), d.referenceId(), d.scheduledFor())
                .orElseGet(() -> {
                    NotificationLog n = new NotificationLog();
                    n.setUserId(d.userId());
                    n.setType(d.type());
                    n.setReferenceId(d.referenceId());
                    n.setScheduledFor(d.scheduledFor());
                    return n;
                });
        if (entry.isSent() || entry.getAttempts() >= MAX_ATTEMPTS) return false;

        entry.setAttempts(entry.getAttempts() + 1);
        boolean ok;
        try {
            List<InlineButton> buttons = d.callbackData() == null
                    ? List.of() : List.of(new InlineButton("✅ Hecho", d.callbackData()));
            telegram.sendMessage(d.chatId(), d.text(), buttons);
            entry.setSent(true);
            entry.setSentAt(clock.instant());
            entry.setLastError(null);
            ok = true;
        } catch (Exception e) {
            String msg = String.valueOf(e.getMessage());
            entry.setLastError(msg.length() > 500 ? msg.substring(0, 500) : msg);
            log.warn("Falló el envío de recordatorio {} #{}: {}", d.type(), d.referenceId(), msg);
            ok = false;
        }
        notifications.save(entry);
        return ok;
    }
}
