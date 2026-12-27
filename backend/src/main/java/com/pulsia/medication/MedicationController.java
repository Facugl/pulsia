package com.pulsia.medication;

import com.pulsia.medication.MedicationDtos.*;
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
@RequestMapping("/api/medications")
@Tag(name = "Medicación")
public class MedicationController {

    private final MedicationService service;

    public MedicationController(MedicationService service) {
        this.service = service;
    }

    @GetMapping
    public List<MedicationResponse> list(@AuthenticationPrincipal AuthUser user) {
        return service.list(user.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MedicationResponse create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody MedicationRequest req) {
        return service.create(user.id(), req);
    }

    @PutMapping("/{id}")
    public MedicationResponse update(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                     @Valid @RequestBody MedicationRequest req) {
        return service.update(user.id(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        service.delete(user.id(), id);
    }

    @GetMapping("/adherence")
    @Operation(summary = "Cumplimiento por día (tomas marcadas / tomas que ya correspondían)")
    public List<DayAdherence> adherence(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.adherence(user.id(), from, to);
    }

    @PutMapping("/{id}/doses")
    @Operation(summary = "Marcar o desmarcar una toma (día + horario) como tomada")
    public DoseResponse setTaken(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                 @Valid @RequestBody TakenRequest req) {
        return service.setTaken(user.id(), id, req.date(), req.time(), req.taken());
    }
}
