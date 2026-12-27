package com.pulsia.week;

import com.pulsia.appointment.AppointmentDtos.AppointmentResponse;
import com.pulsia.diet.DietDtos.DietEntryResponse;
import com.pulsia.medication.MedicationDtos.DoseResponse;
import com.pulsia.study.StudyDtos.StudyResponse;
import com.pulsia.vitals.VitalsDtos.BloodPressureResponse;
import com.pulsia.vitals.VitalsDtos.GlucoseResponse;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

public final class WeekDtos {
    private WeekDtos() {}

    public record DayView(LocalDate date, DayOfWeek dayOfWeek, boolean today,
                          List<DietEntryResponse> diet,
                          List<StudyResponse> studies,
                          List<AppointmentResponse> appointments,
                          List<DoseResponse> medications) {}

    public record WeekView(LocalDate weekStart, LocalDate weekEnd, LocalDate today, List<DayView> days) {}

    public record DashboardView(LocalDate today, LocalDate weekStart, LocalDate weekEnd,
                                DayView todayView,
                                List<AppointmentResponse> upcomingAppointments,
                                List<StudyResponse> pendingStudies,
                                int dosesTaken, int dosesTotal,
                                boolean telegramLinked,
                                BloodPressureResponse latestBloodPressure,
                                GlucoseResponse latestGlucose) {}
}
