package com.pulsia.diet;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public final class DietDtos {
    private DietDtos() {}

    public record DietEntryRequest(
            @NotNull LocalDate date,
            @NotNull MealType mealType,
            @NotBlank @Size(max = 500) String description,
            Boolean completed) {}

    /** Cualquier día de la semana origen y cualquier día de la semana destino. */
    public record CopyWeekRequest(@NotNull LocalDate from, @NotNull LocalDate to) {}

    public record CopyWeekResponse(int copied, int skipped) {}

    public record DietEntryResponse(Long id, LocalDate date, MealType mealType, String description, boolean completed) {
        public static DietEntryResponse from(DietEntry e) {
            return new DietEntryResponse(e.getId(), e.getDate(), e.getMealType(), e.getDescription(), e.isCompleted());
        }
    }
}
