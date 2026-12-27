package com.pulsia.telegram;

import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TelegramLinkIntegrationTest extends IntegrationTest {

    @Autowired TelegramUpdateHandler handler;

    @BeforeEach
    void enableTelegram() {
        when(telegram.isEnabled()).thenReturn(true);
    }

    private void userWritesStart(long chatId) throws Exception {
        handler.handle(read("""
                {"update_id": 1, "message": {"message_id": 10, "chat": {"id": %d}, "text": "/start"}}
                """.formatted(chatId)));
    }

    private String codeFor(long chatId) {
        return jdbc.queryForObject("select code from telegram_link_codes where chat_id = ? order by id desc limit 1",
                String.class, chatId);
    }

    @Test
    void startCommandRepliesWithCodeAndLinkingAssociatesChat() throws Exception {
        String token = register("ana@test.com");
        userWritesStart(555L);
        String code = codeFor(555L);
        verify(telegram).sendMessage(eq(555L), contains(code));

        mvc.perform(auth(get("/api/telegram/status"), token))
                .andExpect(jsonPath("$.linked").value(false))
                .andExpect(jsonPath("$.botConfigured").value(true))
                .andExpect(jsonPath("$.botUsername").value("PulsitoTestBot"));

        mvc.perform(auth(post("/api/telegram/link"), token).content(toJson(Map.of("code", code.toLowerCase()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linked").value(true));

        assertThat(jdbc.queryForObject("select telegram_chat_id from users where email='ana@test.com'", Long.class))
                .isEqualTo(555L);
        verify(telegram).sendMessage(eq(555L), contains("vinculada"));

        // El código es de un solo uso
        String beto = register("beto@test.com");
        mvc.perform(auth(post("/api/telegram/link"), beto).content(toJson(Map.of("code", code))))
                .andExpect(status().isBadRequest());

        mvc.perform(auth(delete("/api/telegram/link"), token))
                .andExpect(jsonPath("$.linked").value(false));
    }

    @Test
    void expiredOrUnknownCodeIsRejected() throws Exception {
        String token = register("ana@test.com");
        userWritesStart(555L);
        String code = codeFor(555L);

        mvc.perform(auth(post("/api/telegram/link"), token).content(toJson(Map.of("code", "ZZZZZZ"))))
                .andExpect(status().isBadRequest());

        clock.set(NOW.plusMinutes(16));
        mvc.perform(auth(post("/api/telegram/link"), token).content(toJson(Map.of("code", code))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void sameChatMovesToTheLastAccountThatLinksIt() throws Exception {
        String ana = register("ana@test.com");
        String beto = register("beto@test.com");
        userWritesStart(555L);
        mvc.perform(auth(post("/api/telegram/link"), ana).content(toJson(Map.of("code", codeFor(555L)))));
        userWritesStart(555L);
        mvc.perform(auth(post("/api/telegram/link"), beto).content(toJson(Map.of("code", codeFor(555L)))))
                .andExpect(jsonPath("$.linked").value(true));

        mvc.perform(auth(get("/api/telegram/status"), ana)).andExpect(jsonPath("$.linked").value(false));
    }

    @Test
    void webhookRequiresSecretHeader() throws Exception {
        String update = """
                {"update_id": 2, "message": {"message_id": 11, "chat": {"id": 777}, "text": "/start"}}""";
        mvc.perform(post("/api/telegram/webhook").contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/telegram/webhook").contentType(MediaType.APPLICATION_JSON).content(update)
                        .header("X-Telegram-Bot-Api-Secret-Token", "incorrecto"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/telegram/webhook").contentType(MediaType.APPLICATION_JSON).content(update)
                        .header("X-Telegram-Bot-Api-Secret-Token", "test-webhook-secret"))
                .andExpect(status().isOk());

        verify(telegram).sendMessage(eq(777L), anyString());
        assertThat(codeFor(777L)).hasSize(6);
    }
}
