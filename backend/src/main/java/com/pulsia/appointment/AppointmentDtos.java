package com.pulsia.appointment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

public final class AppointmentDtos {
    private AppointmentDtos() {}

    public record AppointmentRequest(
            @NotNull LocalDate date,
            @NotNull LocalTime time,
            @NotBlank @Size(max = 150) String doctor,
            @Size(max = 100) String specialty,
            @Size(max = 255) String location,
            @Size(max = 500) String notes,
            Boolean completed) {}

    public record AppointmentResponse(Long id, LocalDate date, LocalTime time, String doctor, String specialty,
                                      String location, String notes, boolean completed) {
        public static AppointmentResponse from(DoctorAppointment a) {
            return new AppointmentResponse(a.getId(), a.getDate(), a.getTime(), a.getDoctor(), a.getSpecialty(),
                    a.getLocation(), a.getNotes(), a.isCompleted());
        }
    }
}
