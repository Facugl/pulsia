package com.pulsia.account;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

public final class AccountDtos {
    private AccountDtos() {}

    public record ProfileRequest(@NotBlank @Size(max = 100) String name) {}

    /** Todos opcionales: null desactiva el recordatorio o vuelve a las referencias generales. */
    public record SettingsRequest(
            LocalTime bpReminderTime,
            LocalTime glucoseReminderTime,
            @Min(value = 70, message = "Entre 70 y 250") @Max(value = 250, message = "Entre 70 y 250") Integer targetSystolic,
            @Min(value = 40, message = "Entre 40 y 150") @Max(value = 150, message = "Entre 40 y 150") Integer targetDiastolic,
            @Min(value = 50, message = "Entre 50 y 400") @Max(value = 400, message = "Entre 50 y 400") Integer targetGlucoseFasting,
            @Min(value = 50, message = "Entre 50 y 400") @Max(value = 400, message = "Entre 50 y 400") Integer targetGlucoseAfterMeal) {}

    public record PasswordChangeRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 100, message = "La contraseña debe tener al menos 8 caracteres") String newPassword) {}

    public record DeleteAccountRequest(@NotBlank String password) {}
}
