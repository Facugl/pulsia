package com.pulsia.telegram;

import com.pulsia.common.BadRequestException;
import com.pulsia.common.NotFoundException;
import com.pulsia.config.AppProperties;
import com.pulsia.telegram.TelegramDtos.TelegramStatus;
import com.pulsia.user.User;
import com.pulsia.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Locale;

@Service
public class TelegramLinkService {

    private static final Logger log = LoggerFactory.getLogger(TelegramLinkService.class);
    // Sin caracteres que se confunden (0/O, 1/I)
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TelegramLinkCodeRepository codes;
    private final UserRepository users;
    private final TelegramClient telegram;
    private final AppProperties props;
    private final Clock clock;

    public TelegramLinkService(TelegramLinkCodeRepository codes, UserRepository users, TelegramClient telegram,
                               AppProperties props, Clock clock) {
        this.codes = codes;
        this.users = users;
        this.telegram = telegram;
        this.props = props;
        this.clock = clock;
    }

    /** Se llama cuando alguien escribe /start al bot. */
    @Transactional
    public String createCode(long chatId) {
        String code;
        do {
            code = randomCode();
        } while (codes.existsByCode(code));
        TelegramLinkCode c = new TelegramLinkCode();
        c.setCode(code);
        c.setChatId(chatId);
        c.setExpiresAt(clock.instant().plus(Duration.ofMinutes(props.telegram().linkCodeTtlMinutes())));
        codes.save(c);
        return code;
    }

    /** El usuario pega en la app el código que le dio el bot. */
    @Transactional
    public TelegramStatus link(Long userId, String rawCode) {
        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        TelegramLinkCode c = codes.findByCode(code)
                .filter(x -> !x.isUsed() && x.getExpiresAt().isAfter(clock.instant()))
                .orElseThrow(() -> new BadRequestException("Código inválido o vencido. Escribí /start al bot para pedir uno nuevo."));
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("Usuario no encontrado"));

        // Un chat de Telegram solo puede estar asociado a una cuenta
        users.findByTelegramChatId(c.getChatId())
                .filter(other -> !other.getId().equals(userId))
                .ifPresent(other -> {
                    other.setTelegramChatId(null);
                    users.saveAndFlush(other);
                });

        user.setTelegramChatId(c.getChatId());
        c.setUsed(true);
        trySend(c.getChatId(), "✅ ¡Listo, " + user.getName() + "! Tu cuenta quedó vinculada. "
                + "Te voy a avisar acá de tu medicación, estudios y turnos.");
        return status(user);
    }

    @Transactional
    public TelegramStatus unlink(Long userId) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("Usuario no encontrado"));
        Long chatId = user.getTelegramChatId();
        user.setTelegramChatId(null);
        if (chatId != null) trySend(chatId, "Tu cuenta fue desvinculada. Ya no vas a recibir recordatorios.");
        return status(user);
    }

    @Transactional(readOnly = true)
    public TelegramStatus status(Long userId) {
        return status(users.findById(userId).orElseThrow(() -> new NotFoundException("Usuario no encontrado")));
    }

    private TelegramStatus status(User user) {
        String username = props.telegram().botUsername();
        return new TelegramStatus(user.getTelegramChatId() != null, telegram.isEnabled(),
                username == null || username.isBlank() ? null : username.replaceFirst("^@", ""));
    }

    private void trySend(long chatId, String text) {
        if (!telegram.isEnabled()) return;
        try {
            telegram.sendMessage(chatId, text);
        } catch (Exception e) {
            log.warn("No se pudo enviar mensaje de Telegram: {}", e.getMessage());
        }
    }

    private static String randomCode() {
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        return sb.toString();
    }
}
