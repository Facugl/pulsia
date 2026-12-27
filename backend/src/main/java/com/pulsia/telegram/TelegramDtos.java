package com.pulsia.telegram;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class TelegramDtos {
    private TelegramDtos() {}

    public record LinkRequest(@NotBlank @Size(max = 12) String code) {}

    public record TelegramStatus(boolean linked, boolean botConfigured, String botUsername) {}
}
