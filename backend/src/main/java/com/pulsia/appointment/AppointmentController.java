package com.pulsia.appointment;

import com.pulsia.appointment.AppointmentDtos.*;
import com.pulsia.common.CompletedRequest;
import com.pulsia.security.AuthUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/appointments")
@Tag(name = "Turnos médicos")
public class AppointmentController {

    private final AppointmentService service;

    public AppointmentController(AppointmentService service) {
        this.service = service;
    }

    @GetMapping
    public List<AppointmentResponse> list(@AuthenticationPrincipal AuthUser user,
                                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.list(user.id(), from, to);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody AppointmentRequest req) {
        return service.create(user.id(), req);
    }

    @PutMapping("/{id}")
    public AppointmentResponse update(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                      @Valid @RequestBody AppointmentRequest req) {
        return service.update(user.id(), id, req);
    }

    @PatchMapping("/{id}/completed")
    public AppointmentResponse completed(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                         @Valid @RequestBody CompletedRequest req) {
        return service.setCompleted(user.id(), id, req.completed());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        service.delete(user.id(), id);
    }
}
