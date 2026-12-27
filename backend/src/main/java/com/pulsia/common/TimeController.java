package com.pulsia.common;

import com.pulsia.config.AppProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** Hora del servidor: el frontend la usa para que "hoy" y "ahora" coincidan con los recordatorios. */
@RestController
@Tag(name = "Hora")
public class TimeController {

    public record TimeResponse(LocalDateTime now, String zone) {}

    private final Clock clock;
    private final AppProperties props;

    public TimeController(Clock clock, AppProperties props) {
        this.clock = clock;
        this.props = props;
    }

    @GetMapping("/api/time")
    @Operation(summary = "Fecha y hora actuales en la zona de la app (APP_TIMEZONE)")
    public TimeResponse now() {
        return new TimeResponse(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS), props.timezone());
    }
}
