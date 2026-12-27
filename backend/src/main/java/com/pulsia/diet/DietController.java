package com.pulsia.diet;

import com.pulsia.common.CompletedRequest;
import com.pulsia.diet.DietDtos.*;
import com.pulsia.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/diet")
@Tag(name = "Dieta")
public class DietController {

    private final DietService service;

    public DietController(DietService service) {
        this.service = service;
    }

    @GetMapping
    public List<DietEntryResponse> list(@AuthenticationPrincipal AuthUser user,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.list(user.id(), from, to);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DietEntryResponse create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody DietEntryRequest req) {
        return service.create(user.id(), req);
    }

    @PutMapping("/{id}")
    public DietEntryResponse update(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                    @Valid @RequestBody DietEntryRequest req) {
        return service.update(user.id(), id, req);
    }

    @PostMapping("/copy-week")
    @Operation(summary = "Copiar las comidas de una semana a otra")
    public CopyWeekResponse copyWeek(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody CopyWeekRequest req) {
        return service.copyWeek(user.id(), req.from(), req.to());
    }

    @PatchMapping("/{id}/completed")
    public DietEntryResponse completed(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                       @Valid @RequestBody CompletedRequest req) {
        return service.setCompleted(user.id(), id, req.completed());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        service.delete(user.id(), id);
    }
}
