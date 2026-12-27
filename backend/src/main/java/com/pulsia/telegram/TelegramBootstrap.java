package com.pulsia.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import com.pulsia.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Al arrancar registra el webhook (modo webhook) o lo borra (modo polling).
 * En modo polling consulta getUpdates continuamente: no hace falta URL pública (ideal para desarrollo local).
 */
@Component
public class TelegramBootstrap {

    private static final Logger log = LoggerFactory.getLogger(TelegramBootstrap.class);

    private final TelegramClient telegram;
    private final TelegramUpdateHandler handler;
    private final AppProperties.Telegram config;
    private volatile boolean ready;
    private long offset;
    private long pausedUntil;

    public TelegramBootstrap(TelegramClient telegram, TelegramUpdateHandler handler, AppProperties props) {
        this.telegram = telegram;
        this.handler = handler;
        this.config = props.telegram();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (!telegram.isEnabled()) return;
        try {
            if (isMode("webhook")) {
                if (config.webhookUrl() == null || config.webhookUrl().isBlank()
                        || config.webhookSecret() == null || config.webhookSecret().isBlank()) {
                    log.warn("TELEGRAM_MODE=webhook requiere TELEGRAM_WEBHOOK_URL y TELEGRAM_WEBHOOK_SECRET");
                    return;
                }
                String url = config.webhookUrl().replaceAll("/+$", "") + "/api/telegram/webhook";
                telegram.setWebhook(url, config.webhookSecret());
                log.info("Webhook de Telegram registrado en {}", url);
            } else if (isMode("polling")) {
                telegram.deleteWebhook();
                ready = true;
                log.info("Telegram en modo polling");
            }
        } catch (Exception e) {
            log.error("No se pudo inicializar Telegram: {}", e.getMessage());
        }
    }

    @Scheduled(fixedDelay = 1000)
    public void poll() {
        if (!ready || System.currentTimeMillis() < pausedUntil) return;
        try {
            JsonNode updates = telegram.getUpdates(offset, 25);
            for (JsonNode u : updates) {
                offset = u.path("update_id").asLong() + 1;
                handler.handle(u);
            }
        } catch (Exception e) {
            log.warn("Error consultando Telegram ({}), reintento en 30s", e.getMessage());
            pausedUntil = System.currentTimeMillis() + 30_000;
        }
    }

    private boolean isMode(String mode) {
        return mode.equalsIgnoreCase(config.mode());
    }
}
