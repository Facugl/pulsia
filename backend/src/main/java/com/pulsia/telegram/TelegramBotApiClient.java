package com.pulsia.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import com.pulsia.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class TelegramBotApiClient implements TelegramClient {

    private static final Logger log = LoggerFactory.getLogger(TelegramBotApiClient.class);

    private final boolean enabled;
    private final RestClient http;

    public TelegramBotApiClient(AppProperties props) {
        AppProperties.Telegram tg = props.telegram();
        this.enabled = tg.hasToken() && !"disabled".equalsIgnoreCase(tg.mode());
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(40));
        this.http = RestClient.builder()
                // El token va solo en la URL base: nunca se loguea
                .baseUrl("https://api.telegram.org/bot" + (tg.hasToken() ? tg.botToken() : "disabled") + "/")
                .requestFactory(factory)
                .build();
        if (!enabled) {
            log.info("Telegram deshabilitado (sin TELEGRAM_BOT_TOKEN o TELEGRAM_MODE=disabled)");
        }
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public void sendMessage(long chatId, String text, List<InlineButton> buttons) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("chat_id", chatId);
        body.put("text", text);
        if (buttons != null && !buttons.isEmpty()) {
            List<Map<String, String>> row = buttons.stream()
                    .map(b -> Map.of("text", b.text(), "callback_data", b.callbackData()))
                    .toList();
            body.put("reply_markup", Map.of("inline_keyboard", List.of(row)));
        }
        call("sendMessage", body);
    }

    @Override
    public void editMessageText(long chatId, long messageId, String text) {
        call("editMessageText", Map.of("chat_id", chatId, "message_id", messageId, "text", text));
    }

    @Override
    public void answerCallbackQuery(String callbackQueryId, String text) {
        call("answerCallbackQuery", Map.of("callback_query_id", callbackQueryId, "text", text));
    }

    @Override
    public JsonNode getUpdates(long offset, int timeoutSeconds) {
        JsonNode res = call("getUpdates", Map.of("offset", offset, "timeout", timeoutSeconds,
                "allowed_updates", List.of("message", "callback_query")));
        return res.path("result");
    }

    @Override
    public void setWebhook(String url, String secretToken) {
        call("setWebhook", Map.of("url", url, "secret_token", secretToken,
                "allowed_updates", List.of("message", "callback_query")));
    }

    @Override
    public void deleteWebhook() {
        call("deleteWebhook", Map.of());
    }

    private JsonNode call(String method, Map<String, ?> body) {
        if (!enabled) {
            throw new IllegalStateException("Telegram no está configurado");
        }
        JsonNode res = http.post().uri(method)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
        if (res == null || !res.path("ok").asBoolean(false)) {
            throw new IllegalStateException("Telegram " + method + " falló: "
                    + (res == null ? "sin respuesta" : res.path("description").asText()));
        }
        return res;
    }
}
