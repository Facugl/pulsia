package com.pulsia.auth;

import com.pulsia.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PasswordResetIntegrationTest extends IntegrationTest {

    private static final long CHAT = 777L;

    @BeforeEach
    void enableTelegram() {
        when(telegram.isEnabled()).thenReturn(true);
    }

    private ResultActions request(String email) throws Exception {
        return mvc.perform(post("/api/auth/password-reset/request").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("email", email))));
    }

    private ResultActions confirm(String email, String code, String password) throws Exception {
        return mvc.perform(post("/api/auth/password-reset/confirm").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("email", email, "code", code, "newPassword", password))));
    }

    private String sentCode() {
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(telegram, atLeastOnce()).sendMessage(eq(CHAT), text.capture());
        Matcher m = Pattern.compile("\\b(\\d{6})\\b").matcher(text.getValue());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    @Test
    void resetWithCodeSentByTelegram() throws Exception {
        String oldToken = register("ana@test.com");
        jdbc.update("update users set telegram_chat_id = ? where email = 'ana@test.com'", CHAT);
        clock.advanceSeconds(5);

        request("Ana@Test.com").andExpect(status().isAccepted());
        String code = sentCode();
        String wrong = code.equals("000000") ? "111111" : "000000";

        confirm("ana@test.com", wrong, "nuevaClave123").andExpect(status().isBadRequest());
        confirm("ana@test.com", code, "nuevaClave123").andExpect(status().isNoContent());

        // El código no se puede volver a usar, y la sesión vieja se cierra
        confirm("ana@test.com", code, "otraClave123").andExpect(status().isBadRequest());
        mvc.perform(auth(get("/api/auth/me"), oldToken)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", "ana@test.com", "password", "nuevaClave123"))))
                .andExpect(status().isOk());
        // El código se guarda hasheado
        assertThat(jdbc.queryForObject("select code_hash from password_reset_codes", String.class)).isNotEqualTo(code);
    }

    @Test
    void sameAnswerWhetherOrNotTheAccountExistsOrIsLinked() throws Exception {
        register("ana@test.com"); // sin Telegram vinculado
        request("ana@test.com").andExpect(status().isAccepted());
        request("nadie@test.com").andExpect(status().isAccepted());
        verify(telegram, never()).sendMessage(anyLong(), anyString());
        verify(telegram, never()).sendMessage(anyLong(), anyString(), anyList());
    }

    @Test
    void codeIsBlockedAfterTooManyWrongAttemptsAndExpires() throws Exception {
        register("ana@test.com");
        jdbc.update("update users set telegram_chat_id = ? where email = 'ana@test.com'", CHAT);

        request("ana@test.com");
        String code = sentCode();
        String wrong = code.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < PasswordResetService.MAX_CODE_ATTEMPTS; i++) {
            confirm("ana@test.com", wrong, "nuevaClave123").andExpect(status().isBadRequest());
        }
        confirm("ana@test.com", code, "nuevaClave123").andExpect(status().isBadRequest());

        // Un código nuevo (pasado el minuto de espera) que vence sin usarse
        clock.advanceMinutes(2);
        reset(telegram);
        when(telegram.isEnabled()).thenReturn(true);
        request("ana@test.com");
        String second = sentCode();
        clock.advanceMinutes(16);
        confirm("ana@test.com", second, "nuevaClave123").andExpect(status().isBadRequest());
    }
}
