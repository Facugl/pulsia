package com.pulsia.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;
import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(String env, String timezone, Cors cors, Jwt jwt, Security security,
                            Reminders reminders, Telegram telegram) {

    /** Valor de ejemplo de application.yml: solo para desarrollo. */
    public static final String DEV_JWT_SECRET = "dev-only-secret-cambiar-en-produccion-0123456789";

    public boolean isProduction() {
        return "prod".equalsIgnoreCase(env) || "production".equalsIgnoreCase(env);
    }

    public ZoneId zoneId() {
        return ZoneId.of(timezone);
    }

    public record Cors(List<String> allowedOrigins) {}

    public record Jwt(String secret, long expirationHours) {}

    public record Security(int maxLoginAttempts, int lockMinutes, int resetCodeTtlMinutes) {}

    public record Reminders(boolean enabled, String cron, int leadMinutes, int graceMinutes) {}

    public record Telegram(String botToken, String botUsername, String mode, String webhookUrl,
                           String webhookSecret, int linkCodeTtlMinutes) {
        public boolean hasToken() {
            return botToken != null && !botToken.isBlank();
        }
    }
}
