package com.pulsia.vitals;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class VitalsDtos {
    private VitalsDtos() {}

    public record BloodPressureRequest(
            @NotNull @Min(value = 40, message = "Valor fuera de rango (40-300)")
            @Max(value = 300, message = "Valor fuera de rango (40-300)") Integer systolic,
            @NotNull @Min(value = 20, message = "Valor fuera de rango (20-200)")
            @Max(value = 200, message = "Valor fuera de rango (20-200)") Integer diastolic,
            @NotNull LocalDateTime measuredAt,
            @Size(max = 255) String notes) {}

    public record BloodPressureResponse(Long id, int systolic, int diastolic, LocalDateTime measuredAt, String notes) {
        public static BloodPressureResponse from(BloodPressureReading r) {
            return new BloodPressureResponse(r.getId(), r.getSystolic(), r.getDiastolic(), r.getMeasuredAt(), r.getNotes());
        }
    }

    public record GlucoseRequest(
            @NotNull @Min(value = 10, message = "Valor fuera de rango (10-1000)")
            @Max(value = 1000, message = "Valor fuera de rango (10-1000)") Integer value,
            @NotNull LocalDateTime measuredAt,
            GlucoseMoment moment,
            @Size(max = 255) String notes) {}

    public record GlucoseResponse(Long id, int value, LocalDateTime measuredAt, GlucoseMoment moment, String notes) {
        public static GlucoseResponse from(GlucoseReading r) {
            return new GlucoseResponse(r.getId(), r.getValue(), r.getMeasuredAt(), r.getMoment(), r.getNotes());
        }
    }

    public record LatestVitals(BloodPressureResponse bloodPressure, GlucoseResponse glucose) {}
}
