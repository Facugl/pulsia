package com.pulsia.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 100, message = "La contraseña debe tener al menos 8 caracteres") String password,
            @NotBlank @Size(max = 100) String name) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    /** Preferencias del usuario. Los null significan "desactivado" o "usar referencias generales". */
    public record UserSettings(LocalTime bpReminderTime, LocalTime glucoseReminderTime,
                               Integer targetSystolic, Integer targetDiastolic,
                               Integer targetGlucoseFasting, Integer targetGlucoseAfterMeal) {}

    public record UserResponse(Long id, String email, String name, boolean telegramLinked, UserSettings settings) {}

    public record AuthResponse(String token, UserResponse user) {}

    public record ResetRequest(@NotBlank @Email String email) {}

    public record ResetConfirm(
            @NotBlank @Email String email,
            @NotBlank @Pattern(regexp = "\\d{6}", message = "El código tiene 6 números") String code,
            @NotBlank @Size(min = 8, max = 100, message = "La contraseña debe tener al menos 8 caracteres") String newPassword) {}
}
