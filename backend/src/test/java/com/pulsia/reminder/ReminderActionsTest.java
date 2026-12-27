package com.pulsia.reminder;

import com.pulsia.appointment.AppointmentService;
import com.pulsia.common.NotFoundException;
import com.pulsia.medication.MedicationService;
import com.pulsia.study.StudyService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/** Test unitario (Mockito puro) del parseo de los botones de Telegram. */
@ExtendWith(MockitoExtension.class)
class ReminderActionsTest {

    @Mock MedicationService medications;
    @Mock StudyService studies;
    @Mock AppointmentService appointments;
    @InjectMocks ReminderActions actions;

    @Test
    void callbackDataRoundTrip() {
        String data = ReminderActions.medicationCallback(12L, LocalDate.of(2026, 12, 16), LocalTime.of(8, 0));
        assertThat(data).isEqualTo("MED:12:2026-12-16:08:00");
        assertThat(data.getBytes().length).isLessThanOrEqualTo(64); // límite de Telegram

        assertThat(actions.markDone(1L, data)).isTrue();
        verify(medications).setTaken(1L, 12L, LocalDate.of(2026, 12, 16), LocalTime.of(8, 0), true);
    }

    @Test
    void studyAndAppointmentCallbacks() {
        assertThat(actions.markDone(1L, "STU:5")).isTrue();
        verify(studies).setCompleted(1L, 5L, true);
        assertThat(actions.markDone(1L, "APP:7")).isTrue();
        verify(appointments).setCompleted(1L, 7L, true);
    }

    @Test
    void invalidOrForeignCallbacksReturnFalse() {
        when(studies.setCompleted(1L, 9L, true)).thenThrow(new NotFoundException("no"));
        assertThat(actions.markDone(1L, "STU:9")).isFalse();
        assertThat(actions.markDone(1L, "XXX:1")).isFalse();
        assertThat(actions.markDone(1L, "MED:abc")).isFalse();
        verifyNoInteractions(medications);
    }
}
