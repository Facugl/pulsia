package com.pulsia.medication;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public final class MedicationDtos {
    private MedicationDtos() {}

    public record MedicationRequest(
            @NotBlank @Size(max = 150) String name,
            @NotBlank @Size(max = 100) String dose,
            @NotEmpty(message = "Agregá al menos un horario") List<@NotNull LocalTime> times,
            LocalDate startDate,
            LocalDate endDate,
            Boolean active,
            @Size(max = 500) String notes) {}

    public record MedicationResponse(Long id, String name, String dose, List<LocalTime> times, LocalDate startDate,
                                     LocalDate endDate, boolean active, String notes) {
        public static MedicationResponse from(Medication m) {
            return new MedicationResponse(m.getId(), m.getName(), m.getDose(), m.getTimes().stream().sorted().toList(),
                    m.getStartDate(), m.getEndDate(), m.isActive(), m.getNotes());
        }
    }

    public record TakenRequest(@NotNull LocalDate date, @NotNull LocalTime time, @NotNull Boolean taken) {}

    /** Cumplimiento de un día: tomas marcadas sobre tomas que ya debían tomarse (las futuras no cuentan). */
    public record DayAdherence(LocalDate date, int taken, int due, List<DoseResponse> missed) {}

    /** Una toma concreta (medicación + día + horario). */
    public record DoseResponse(Long medicationId, String name, String dose, LocalDate date, LocalTime time,
                               boolean taken, Instant takenAt) {}
}
