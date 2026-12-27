package com.pulsia.account;

import com.pulsia.account.AccountDtos.*;
import com.pulsia.auth.AuthDtos.AuthResponse;
import com.pulsia.auth.AuthDtos.UserResponse;
import com.pulsia.auth.AuthService;
import com.pulsia.common.BadRequestException;
import com.pulsia.common.NotFoundException;
import com.pulsia.user.User;
import com.pulsia.user.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.temporal.ChronoUnit;

@Service
@Transactional
public class AccountService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AuthService auth;
    private final Clock clock;

    public AccountService(UserRepository users, PasswordEncoder encoder, AuthService auth, Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.auth = auth;
        this.clock = clock;
    }

    public UserResponse updateProfile(Long userId, ProfileRequest req) {
        User u = get(userId);
        u.setName(req.name().trim());
        return AuthService.toUser(u);
    }

    public UserResponse updateSettings(Long userId, SettingsRequest req) {
        if ((req.targetSystolic() == null) != (req.targetDiastolic() == null)) {
            throw new BadRequestException("Para el objetivo de presión completá la máxima y la mínima, o dejá las dos vacías");
        }
        if (req.targetSystolic() != null && req.targetSystolic() <= req.targetDiastolic()) {
            throw new BadRequestException("En el objetivo de presión, la máxima debe ser mayor que la mínima");
        }
        User u = get(userId);
        u.setBpReminderTime(req.bpReminderTime() == null ? null : req.bpReminderTime().withSecond(0).withNano(0));
        u.setGlucoseReminderTime(req.glucoseReminderTime() == null ? null : req.glucoseReminderTime().withSecond(0).withNano(0));
        u.setTargetSystolic(toShort(req.targetSystolic()));
        u.setTargetDiastolic(toShort(req.targetDiastolic()));
        u.setTargetGlucoseFasting(toShort(req.targetGlucoseFasting()));
        u.setTargetGlucoseAfterMeal(toShort(req.targetGlucoseAfterMeal()));
        return AuthService.toUser(u);
    }

    /** Cambia la contraseña, cierra las demás sesiones y devuelve un token nuevo para esta. */
    public AuthResponse changePassword(Long userId, PasswordChangeRequest req) {
        User u = get(userId);
        if (!encoder.matches(req.currentPassword(), u.getPasswordHash())) {
            throw new BadRequestException("La contraseña actual no es correcta");
        }
        u.setPasswordHash(encoder.encode(req.newPassword()));
        u.setCredentialsChangedAt(clock.instant().truncatedTo(ChronoUnit.SECONDS));
        return auth.toAuth(u);
    }

    /** Borra la cuenta y todos sus datos (las tablas hijas tienen ON DELETE CASCADE). */
    public void delete(Long userId, DeleteAccountRequest req) {
        User u = get(userId);
        if (!encoder.matches(req.password(), u.getPasswordHash())) {
            throw new BadRequestException("La contraseña no es correcta");
        }
        users.delete(u);
    }

    private User get(Long userId) {
        return users.findById(userId).orElseThrow(() -> new NotFoundException("Usuario no encontrado"));
    }

    private static Short toShort(Integer i) {
        return i == null ? null : i.shortValue();
    }
}
