package com.pulsia.account;

import com.pulsia.account.AccountDtos.*;
import com.pulsia.auth.AuthDtos.AuthResponse;
import com.pulsia.auth.AuthDtos.UserResponse;
import com.pulsia.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/account")
@Tag(name = "Cuenta")
public class AccountController {

    private final AccountService service;

    public AccountController(AccountService service) {
        this.service = service;
    }

    @PutMapping("/profile")
    @Operation(summary = "Cambiar el nombre")
    public UserResponse profile(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody ProfileRequest req) {
        return service.updateProfile(user.id(), req);
    }

    @PutMapping("/settings")
    @Operation(summary = "Recordatorios de medición y objetivos de presión y glucosa")
    public UserResponse settings(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody SettingsRequest req) {
        return service.updateSettings(user.id(), req);
    }

    @PutMapping("/password")
    @Operation(summary = "Cambiar la contraseña (cierra las otras sesiones y devuelve un token nuevo)")
    public AuthResponse password(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody PasswordChangeRequest req) {
        return service.changePassword(user.id(), req);
    }

    @PostMapping("/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar la cuenta y todos sus datos (pide la contraseña)")
    public void delete(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody DeleteAccountRequest req) {
        service.delete(user.id(), req);
    }
}
