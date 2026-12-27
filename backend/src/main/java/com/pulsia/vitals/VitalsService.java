package com.pulsia.vitals;

import com.pulsia.common.BadRequestException;
import com.pulsia.common.NotFoundException;
import com.pulsia.vitals.VitalsDtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
@Transactional
public class VitalsService {

    /** Rango por defecto del historial cuando no se indica "desde". */
    static final int DEFAULT_HISTORY_DAYS = 30;
    /** Tolerancia para relojes del celular algo adelantados respecto del servidor. */
    private static final int FUTURE_TOLERANCE_MINUTES = 5;

    private final BloodPressureReadingRepository pressure;
    private final GlucoseReadingRepository glucose;
    private final Clock clock;

    public VitalsService(BloodPressureReadingRepository pressure, GlucoseReadingRepository glucose, Clock clock) {
        this.pressure = pressure;
        this.glucose = glucose;
        this.clock = clock;
    }

    // ---------- Presión arterial ----------

    @Transactional(readOnly = true)
    public List<BloodPressureResponse> listPressure(Long userId, LocalDate from, LocalDate to) {
        Range r = range(from, to);
        return pressure.findByUserIdAndMeasuredAtBetweenOrderByMeasuredAtDesc(userId, r.from(), r.to())
                .stream().map(BloodPressureResponse::from).toList();
    }

    public BloodPressureResponse createPressure(Long userId, BloodPressureRequest req) {
        BloodPressureReading r = new BloodPressureReading();
        r.setUserId(userId);
        apply(r, req);
        return BloodPressureResponse.from(pressure.save(r));
    }

    public BloodPressureResponse updatePressure(Long userId, Long id, BloodPressureRequest req) {
        BloodPressureReading r = getPressure(userId, id);
        apply(r, req);
        return BloodPressureResponse.from(r);
    }

    public void deletePressure(Long userId, Long id) {
        pressure.delete(getPressure(userId, id));
    }

    private BloodPressureReading getPressure(Long userId, Long id) {
        return pressure.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("Medición de presión no encontrada"));
    }

    private void apply(BloodPressureReading r, BloodPressureRequest req) {
        range(req.systolic(), 40, 300, "La presión máxima");
        range(req.diastolic(), 20, 200, "La presión mínima");
        if (req.systolic() <= req.diastolic()) {
            throw new BadRequestException("La presión sistólica (máxima) debe ser mayor que la diastólica (mínima)");
        }
        checkNotFuture(req.measuredAt());
        r.setSystolic(req.systolic().shortValue());
        r.setDiastolic(req.diastolic().shortValue());
        r.setMeasuredAt(req.measuredAt().withSecond(0).withNano(0));
        r.setNotes(blankToNull(req.notes()));
    }

    // ---------- Glucosa ----------

    @Transactional(readOnly = true)
    public List<GlucoseResponse> listGlucose(Long userId, LocalDate from, LocalDate to) {
        Range r = range(from, to);
        return glucose.findByUserIdAndMeasuredAtBetweenOrderByMeasuredAtDesc(userId, r.from(), r.to())
                .stream().map(GlucoseResponse::from).toList();
    }

    public GlucoseResponse createGlucose(Long userId, GlucoseRequest req) {
        GlucoseReading r = new GlucoseReading();
        r.setUserId(userId);
        apply(r, req);
        return GlucoseResponse.from(glucose.save(r));
    }

    public GlucoseResponse updateGlucose(Long userId, Long id, GlucoseRequest req) {
        GlucoseReading r = getGlucose(userId, id);
        apply(r, req);
        return GlucoseResponse.from(r);
    }

    public void deleteGlucose(Long userId, Long id) {
        glucose.delete(getGlucose(userId, id));
    }

    private GlucoseReading getGlucose(Long userId, Long id) {
        return glucose.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("Medición de glucosa no encontrada"));
    }

    private void apply(GlucoseReading r, GlucoseRequest req) {
        range(req.value(), 10, 1000, "La glucosa");
        checkNotFuture(req.measuredAt());
        r.setValue(req.value().shortValue());
        r.setMeasuredAt(req.measuredAt().withSecond(0).withNano(0));
        r.setMoment(req.moment());
        r.setNotes(blankToNull(req.notes()));
    }

    // ---------- Última medición (dashboard) ----------

    @Transactional(readOnly = true)
    public LatestVitals latest(Long userId) {
        return new LatestVitals(
                pressure.findFirstByUserIdOrderByMeasuredAtDesc(userId).map(BloodPressureResponse::from).orElse(null),
                glucose.findFirstByUserIdOrderByMeasuredAtDesc(userId).map(GlucoseResponse::from).orElse(null));
    }

    // ---------- Helpers ----------

    private record Range(LocalDateTime from, LocalDateTime to) {}

    /** Fechas inclusivas. Por defecto, los últimos 30 días hasta hoy. */
    private Range range(LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now(clock);
        LocalDate start = from != null ? from : end.minusDays(DEFAULT_HISTORY_DAYS - 1);
        if (start.isAfter(end)) throw new BadRequestException("'from' no puede ser posterior a 'to'");
        return new Range(start.atStartOfDay(), end.atTime(LocalTime.MAX));
    }

    private void checkNotFuture(LocalDateTime measuredAt) {
        if (measuredAt.isAfter(LocalDateTime.now(clock).plusMinutes(FUTURE_TOLERANCE_MINUTES))) {
            throw new BadRequestException("La fecha y hora de la medición no puede ser futura");
        }
    }

    /** Los DTO ya validan con @Min/@Max; esto cubre los otros caminos de entrada (por ejemplo, Telegram). */
    private static void range(int value, int min, int max, String what) {
        if (value < min || value > max) {
            throw new BadRequestException(what + " debe estar entre " + min + " y " + max);
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
