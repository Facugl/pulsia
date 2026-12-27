package com.pulsia.auth;

import com.pulsia.auth.AuthDtos.ResetConfirm;
import com.pulsia.common.BadRequestException;
import com.pulsia.config.AppProperties;
import com.pulsia.telegram.TelegramClient;
import com.pulsia.user.User;
import com.pulsia.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * "Olvidé mi contraseña" sin emails: se manda un código de 6 números al Telegram vinculado.
 * La respuesta es siempre la misma, exista o no la cuenta, para no revelar qué emails están registrados.
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    static final int MAX_CODE_ATTEMPTS = 5;
    /** Mínimo entre dos pedidos de código para la misma cuenta. */
    private static final Duration RESEND_GAP = Duration.ofMinutes(1);
    private static final String INVALID = "El código es incorrecto o venció. Pedí uno nuevo.";

    private final UserRepository users;
    private final PasswordResetCodeRepository codes;
    private final PasswordEncoder encoder;
    private final TelegramClient telegram;
    private final Clock clock;
    private final Duration ttl;
    private final SecureRandom random = new SecureRandom();

    public PasswordResetService(UserRepository users, PasswordResetCodeRepository codes, PasswordEncoder encoder,
                                TelegramClient telegram, Clock clock, AppProperties props) {
        this.users = users;
        this.codes = codes;
        this.encoder = encoder;
        this.telegram = telegram;
        this.clock = clock;
        this.ttl = Duration.ofMinutes(props.security().resetCodeTtlMinutes());
    }

    @Transactional
    public void request(String email) {
        User user = users.findByEmailIgnoreCase(email.trim()).orElse(null);
        if (user == null || user.getTelegramChatId() == null || !telegram.isEnabled()) return;

        Instant now = clock.instant();
        boolean tooSoon = codes.findFirstByUserIdOrderByCreatedAtDesc(user.getId())
                .map(c -> c.getCreatedAt().plus(RESEND_GAP).isAfter(now)).orElse(false);
        if (tooSoon) return;

        String code = "%06d".formatted(random.nextInt(1_000_000));
        PasswordResetCode c = new PasswordResetCode();
        c.setUserId(user.getId());
        c.setCodeHash(encoder.encode(code));
        c.setCreatedAt(now);
        c.setExpiresAt(now.plus(ttl));
        codes.save(c);
        try {
            telegram.sendMessage(user.getTelegramChatId(), """
                    🔐 Tu código para cambiar la contraseña de Pulsia es:
                    %s

                    Vence en %d minutos. Si no lo pediste vos, ignorá este mensaje: tu contraseña no cambia."""
                    .formatted(code, ttl.toMinutes()));
        } catch (RuntimeException e) {
            log.warn("No se pudo enviar el código de recuperación al usuario {}: {}", user.getId(), e.getMessage());
        }
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public void confirm(ResetConfirm req) {
        User user = users.findByEmailIgnoreCase(req.email().trim()).orElseThrow(() -> new BadRequestException(INVALID));
        PasswordResetCode c = codes.findFirstByUserIdOrderByCreatedAtDesc(user.getId())
                .filter(x -> !x.isUsed() && x.getExpiresAt().isAfter(clock.instant()) && x.getAttempts() < MAX_CODE_ATTEMPTS)
                .orElseThrow(() -> new BadRequestException(INVALID));

        c.setAttempts(c.getAttempts() + 1);
        if (!encoder.matches(req.code(), c.getCodeHash())) {
            throw new BadRequestException(INVALID); // el intento queda contado
        }
        c.setUsed(true);
        user.setPasswordHash(encoder.encode(req.newPassword()));
        user.setCredentialsChangedAt(clock.instant().truncatedTo(ChronoUnit.SECONDS));
    }
}
