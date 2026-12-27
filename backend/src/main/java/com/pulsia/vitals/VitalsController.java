package com.pulsia.vitals;

import com.pulsia.security.AuthUser;
import com.pulsia.vitals.VitalsDtos.*;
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
@RequestMapping("/api/vitals")
@Tag(name = "Signos vitales", description = "Presión arterial y glucosa")
public class VitalsController {

    private final VitalsService service;

    public VitalsController(VitalsService service) {
        this.service = service;
    }

    @GetMapping("/latest")
    @Operation(summary = "Última medición de presión y de glucosa")
    public LatestVitals latest(@AuthenticationPrincipal AuthUser user) {
        return service.latest(user.id());
    }

    // ---------- Presión ----------

    @GetMapping("/blood-pressure")
    @Operation(summary = "Historial de presión (más reciente primero). Sin fechas: últimos 30 días")
    public List<BloodPressureResponse> listPressure(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.listPressure(user.id(), from, to);
    }

    @PostMapping("/blood-pressure")
    @ResponseStatus(HttpStatus.CREATED)
    public BloodPressureResponse createPressure(@AuthenticationPrincipal AuthUser user,
                                                @Valid @RequestBody BloodPressureRequest req) {
        return service.createPressure(user.id(), req);
    }

    @PutMapping("/blood-pressure/{id}")
    public BloodPressureResponse updatePressure(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                @Valid @RequestBody BloodPressureRequest req) {
        return service.updatePressure(user.id(), id, req);
    }

    @DeleteMapping("/blood-pressure/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePressure(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        service.deletePressure(user.id(), id);
    }

    // ---------- Glucosa ----------

    @GetMapping("/glucose")
    @Operation(summary = "Historial de glucosa (más reciente primero). Sin fechas: últimos 30 días")
    public List<GlucoseResponse> listGlucose(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.listGlucose(user.id(), from, to);
    }

    @PostMapping("/glucose")
    @ResponseStatus(HttpStatus.CREATED)
    public GlucoseResponse createGlucose(@AuthenticationPrincipal AuthUser user,
                                         @Valid @RequestBody GlucoseRequest req) {
        return service.createGlucose(user.id(), req);
    }

    @PutMapping("/glucose/{id}")
    public GlucoseResponse updateGlucose(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                         @Valid @RequestBody GlucoseRequest req) {
        return service.updateGlucose(user.id(), id, req);
    }

    @DeleteMapping("/glucose/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteGlucose(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        service.deleteGlucose(user.id(), id);
    }
}
