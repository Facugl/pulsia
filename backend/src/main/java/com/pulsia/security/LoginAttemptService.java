package com.pulsia.security;

import com.pulsia.common.TooManyRequestsException;
import com.pulsia.config.AppProperties;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Freno a la prueba de contraseñas: después de N intentos fallidos para un email, bloquea
 * los logins de ese email durante unos minutos. En memoria: alcanza para una sola instancia.
 */
@Service
public class LoginAttemptService {

    private record Attempts(int failures, Instant firstFailure, Instant lockedUntil) {}

    private final Map<String, Attempts> byEmail = new ConcurrentHashMap<>();
    private final int maxAttempts;
    private final Duration lock;
    private final Clock clock;

    public LoginAttemptService(AppProperties props, Clock clock) {
        this.maxAttempts = props.security().maxLoginAttempts();
        this.lock = Duration.ofMinutes(props.security().lockMinutes());
        this.clock = clock;
    }

    private static String key(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /** Lanza 429 si el email está bloqueado. */
    public void checkAllowed(String email) {
        Attempts a = byEmail.get(key(email));
        Instant now = clock.instant();
        if (a != null && a.lockedUntil() != null && now.isBefore(a.lockedUntil())) {
            long minutes = Math.max(1, (Duration.between(now, a.lockedUntil()).toSeconds() + 59) / 60); // redondeo hacia arriba
            throw new TooManyRequestsException(
                    "Demasiados intentos fallidos. Probá de nuevo en " + minutes + (minutes == 1 ? " minuto." : " minutos."));
        }
    }

    public void recordFailure(String email) {
        Instant now = clock.instant();
        byEmail.compute(key(email), (k, a) -> {
            // Los fallos viejos (fuera de la ventana) o un bloqueo vencido empiezan de cero
            if (a == null || now.isAfter(a.firstFailure().plus(lock))
                    || (a.lockedUntil() != null && !now.isBefore(a.lockedUntil()))) {
                a = new Attempts(0, now, null);
            }
            int failures = a.failures() + 1;
            return new Attempts(failures, a.firstFailure(), failures >= maxAttempts ? now.plus(lock) : null);
        });
    }

    public void recordSuccess(String email) {
        byEmail.remove(key(email));
    }

    /** Olvida todos los intentos (usado por los tests). */
    public void clear() {
        byEmail.clear();
    }
}
