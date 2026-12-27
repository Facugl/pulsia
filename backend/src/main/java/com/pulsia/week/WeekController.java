package com.pulsia.week;

import com.pulsia.security.AuthUser;
import com.pulsia.week.WeekDtos.DashboardView;
import com.pulsia.week.WeekDtos.WeekView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@Tag(name = "Vista semanal")
public class WeekController {

    private final WeekService service;

    public WeekController(WeekService service) {
        this.service = service;
    }

    @GetMapping("/api/week")
    @Operation(summary = "Semana (lunes a domingo) que contiene la fecha indicada; por defecto, la actual")
    public WeekView week(@AuthenticationPrincipal AuthUser user,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.week(user.id(), date);
    }

    @GetMapping("/api/dashboard")
    @Operation(summary = "Resumen de hoy y de la semana actual")
    public DashboardView dashboard(@AuthenticationPrincipal AuthUser user) {
        return service.dashboard(user.id());
    }
}
