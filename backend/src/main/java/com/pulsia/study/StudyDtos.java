package com.pulsia.study;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

public final class StudyDtos {
    private StudyDtos() {}

    public record StudyRequest(
            @NotNull LocalDate date,
            @NotNull LocalTime time,
            @NotBlank @Size(max = 150) String name,
            @Size(max = 500) String notes,
            Boolean completed) {}

    public record StudyResponse(Long id, LocalDate date, LocalTime time, String name, String notes, boolean completed) {
        public static StudyResponse from(MedicalStudy s) {
            return new StudyResponse(s.getId(), s.getDate(), s.getTime(), s.getName(), s.getNotes(), s.isCompleted());
        }
    }
}
