package com.pulsia.reminder;

import com.pulsia.appointment.AppointmentService;
import com.pulsia.medication.MedicationService;
import com.pulsia.study.StudyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Traduce el callback_data de un botón "Hecho" de Telegram en una acción sobre la base.
 * Formatos: MED:{medId}:{yyyy-MM-dd}:{HH:mm} | STU:{id} | APP:{id}
 */
@Component
public class ReminderActions {

    private static final Logger log = LoggerFactory.getLogger(ReminderActions.class);

    private final MedicationService medications;
    private final StudyService studies;
    private final AppointmentService appointments;

    public ReminderActions(MedicationService medications, StudyService studies, AppointmentService appointments) {
        this.medications = medications;
        this.studies = studies;
        this.appointments = appointments;
    }

    public static String medicationCallback(Long medId, LocalDate date, LocalTime time) {
        return NotificationType.MEDICATION.prefix + ":" + medId + ":" + date + ":" + ReminderService.HHMM.format(time);
    }

    public static String simpleCallback(NotificationType type, Long id) {
        return type.prefix + ":" + id;
    }

    /** @return true si se pudo registrar. Siempre verifica que el ítem pertenezca al usuario. */
    public boolean markDone(Long userId, String data) {
        try {
            String[] p = data.split(":", 3);
            switch (p[0]) {
                case "MED" -> {
                    String[] rest = p[2].split(":", 2); // fecha : HH:mm
                    medications.setTaken(userId, Long.valueOf(p[1]), LocalDate.parse(rest[0]), LocalTime.parse(rest[1]), true);
                }
                case "STU" -> studies.setCompleted(userId, Long.valueOf(p[1]), true);
                case "APP" -> appointments.setCompleted(userId, Long.valueOf(p[1]), true);
                default -> {
                    return false;
                }
            }
            return true;
        } catch (RuntimeException e) {
            log.info("Callback de Telegram inválido '{}' para usuario {}: {}", data, userId, e.getMessage());
            return false;
        }
    }
}
