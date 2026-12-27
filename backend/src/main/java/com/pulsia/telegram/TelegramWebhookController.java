package com.pulsia.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import com.pulsia.config.AppProperties;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@RestController
@Hidden
public class TelegramWebhookController {

    private final TelegramUpdateHandler handler;
    private final AppProperties props;

    public TelegramWebhookController(TelegramUpdateHandler handler, AppProperties props) {
        this.handler = handler;
        this.props = props;
    }

    @PostMapping("/api/telegram/webhook")
    public ResponseEntity<Void> webhook(
            @RequestHeader(value = "X-Telegram-Bot-Api-Secret-Token", required = false) String secret,
            @RequestBody JsonNode update) {
        String expected = props.telegram().webhookSecret();
        if (expected == null || expected.isBlank() || secret == null
                || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), secret.getBytes(StandardCharsets.UTF_8))) {
            return ResponseEntity.status(403).build();
        }
        handler.handle(update);
        return ResponseEntity.ok().build();
    }
}
