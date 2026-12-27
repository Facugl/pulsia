package com.pulsia.telegram;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/** Abstracción mínima de la Telegram Bot API (en los tests se mockea). */
public interface TelegramClient {

    record InlineButton(String text, String callbackData) {}

    boolean isEnabled();

    void sendMessage(long chatId, String text, List<InlineButton> buttons);

    default void sendMessage(long chatId, String text) {
        sendMessage(chatId, text, List.of());
    }

    void editMessageText(long chatId, long messageId, String text);

    void answerCallbackQuery(String callbackQueryId, String text);

    /** Devuelve el array "result" de getUpdates. */
    JsonNode getUpdates(long offset, int timeoutSeconds);

    void setWebhook(String url, String secretToken);

    void deleteWebhook();
}
