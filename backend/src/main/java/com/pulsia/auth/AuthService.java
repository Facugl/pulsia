package com.pulsia.auth;

import com.pulsia.auth.AuthDtos.*;
import com.pulsia.common.ConflictException;
import com.pulsia.common.NotFoundException;
import com.pulsia.security.JwtService;
import com.pulsia.security.LoginAttemptService;
import com.pulsia.user.User;
import com.pulsia.user.UserRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final LoginAttemptService attempts;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, LoginAttemptService attempts) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.attempts = attempts;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Ya existe una cuenta con ese email");
        }
        User user = new User();
        user.setEmail(email);
        user.setName(req.name().trim());
        user.setPasswordHash(encoder.encode(req.password()));
        users.save(user);
        return toAuth(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        attempts.checkAllowed(req.email());
        Optional<User> user = users.findByEmailIgnoreCase(req.email().trim())
                .filter(u -> encoder.matches(req.password(), u.getPasswordHash()));
        if (user.isEmpty()) {
            attempts.recordFailure(req.email());
            throw new BadCredentialsException("invalid");
        }
        attempts.recordSuccess(req.email());
        return toAuth(user.get());
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return toUser(users.findById(userId).orElseThrow(() -> new NotFoundException("Usuario no encontrado")));
    }

    public AuthResponse toAuth(User user) {
        return new AuthResponse(jwt.generate(user.getId(), user.getEmail()), toUser(user));
    }

    public static UserResponse toUser(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getName(), u.getTelegramChatId() != null, new UserSettings(
                u.getBpReminderTime(), u.getGlucoseReminderTime(),
                toInt(u.getTargetSystolic()), toInt(u.getTargetDiastolic()),
                toInt(u.getTargetGlucoseFasting()), toInt(u.getTargetGlucoseAfterMeal())));
    }

    private static Integer toInt(Short s) {
        return s == null ? null : s.intValue();
    }
}
