package com.pulsia.telegram;

import com.pulsia.security.AuthUser;
import com.pulsia.telegram.TelegramDtos.LinkRequest;
import com.pulsia.telegram.TelegramDtos.TelegramStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/telegram")
@Tag(name = "Telegram")
public class TelegramController {

    private final TelegramLinkService service;

    public TelegramController(TelegramLinkService service) {
        this.service = service;
    }

    @GetMapping("/status")
    public TelegramStatus status(@AuthenticationPrincipal AuthUser user) {
        return service.status(user.id());
    }

    @PostMapping("/link")
    @Operation(summary = "Vincular la cuenta con el código que devuelve el bot al escribirle /start")
    public TelegramStatus link(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody LinkRequest req) {
        return service.link(user.id(), req.code());
    }

    @DeleteMapping("/link")
    public TelegramStatus unlink(@AuthenticationPrincipal AuthUser user) {
        return service.unlink(user.id());
    }
}
