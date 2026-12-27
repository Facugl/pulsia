package com.pulsia.medication;

import com.pulsia.common.BadRequestException;
import com.pulsia.common.NotFoundException;
import com.pulsia.medication.MedicationDtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
public class MedicationService {

    private final MedicationRepository meds;
    private final MedicationLogRepository logs;
    private final Clock clock;

    public MedicationService(MedicationRepository meds, MedicationLogRepository logs, Clock clock) {
        this.meds = meds;
        this.logs = logs;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<MedicationResponse> list(Long userId) {
        return meds.findByUserIdOrderByNameAsc(userId).stream().map(MedicationResponse::from).toList();
    }

    public MedicationResponse create(Long userId, MedicationRequest req) {
        Medication m = new Medication();
        m.setUserId(userId);
        apply(m, req);
        return MedicationResponse.from(meds.save(m));
    }

    public MedicationResponse update(Long userId, Long id, MedicationRequest req) {
        Medication m = get(userId, id);
        apply(m, req);
        return MedicationResponse.from(m);
    }

    public void delete(Long userId, Long id) {
        meds.delete(get(userId, id));
    }

    /** Marca (o desmarca) una toma puntual como tomada. */
    public DoseResponse setTaken(Long userId, Long medicationId, LocalDate date, LocalTime time, boolean taken) {
        Medication m = get(userId, medicationId);
        if (!m.getTimes().contains(time)) {
            throw new BadRequestException("El horario " + time + " no corresponde a " + m.getName());
        }
        if (!m.isScheduledOn(date)) {
            throw new BadRequestException(m.getName() + " no está programada para el " + date);
        }
        MedicationLog log = logs.findByMedicationIdAndDateAndScheduledTime(m.getId(), date, time).orElseGet(() -> {
            MedicationLog l = new MedicationLog();
            l.setMedicationId(m.getId());
            l.setDate(date);
            l.setScheduledTime(time);
            return l;
        });
        log.setTaken(taken);
        log.setTakenAt(taken ? clock.instant() : null);
        logs.save(log);
        return new DoseResponse(m.getId(), m.getName(), m.getDose(), date, time, log.isTaken(), log.getTakenAt());
    }

    /** Todas las tomas programadas de un usuario entre dos fechas, agrupadas por día y ordenadas por hora. */
    @Transactional(readOnly = true)
    public Map<LocalDate, List<DoseResponse>> doses(Long userId, LocalDate from, LocalDate to) {
        List<Medication> active = meds.findActiveOverlapping(List.of(userId), from, to);
        if (active.isEmpty()) return Map.of();

        Map<String, MedicationLog> logIndex = logs.findByMedicationIdInAndDateBetween(
                        active.stream().map(Medication::getId).toList(), from, to)
                .stream().collect(Collectors.toMap(l -> key(l.getMedicationId(), l.getDate(), l.getScheduledTime()), l -> l));

        Map<LocalDate, List<DoseResponse>> result = new TreeMap<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            List<DoseResponse> day = new ArrayList<>();
            for (Medication m : active) {
                if (!m.isScheduledOn(d)) continue;
                for (LocalTime t : m.getTimes()) {
                    MedicationLog l = logIndex.get(key(m.getId(), d, t));
                    day.add(new DoseResponse(m.getId(), m.getName(), m.getDose(), d, t,
                            l != null && l.isTaken(), l == null ? null : l.getTakenAt()));
                }
            }
            day.sort(Comparator.comparing(DoseResponse::time).thenComparing(DoseResponse::name));
            result.put(d, day);
        }
        return result;
    }

    /** Cumplimiento por día entre dos fechas, contando solo las tomas cuyo horario ya pasó. */
    @Transactional(readOnly = true)
    public List<DayAdherence> adherence(Long userId, LocalDate from, LocalDate to) {
        if (from.isAfter(to)) throw new BadRequestException("'from' no puede ser posterior a 'to'");
        if (from.plusDays(366).isBefore(to)) throw new BadRequestException("El rango máximo es de un año");
        LocalDateTime now = LocalDateTime.now(clock);
        Map<LocalDate, List<DoseResponse>> byDay = doses(userId, from, to);
        List<DayAdherence> result = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            List<DoseResponse> due = new ArrayList<>();
            for (DoseResponse dose : byDay.getOrDefault(d, List.of())) {
                if (!d.atTime(dose.time()).isAfter(now)) due.add(dose);
            }
            List<DoseResponse> missed = due.stream().filter(x -> !x.taken()).toList();
            result.add(new DayAdherence(d, due.size() - missed.size(), due.size(), missed));
        }
        return result;
    }

    private static String key(Long medId, LocalDate d, LocalTime t) {
        return medId + "|" + d + "|" + t;
    }

    private Medication get(Long userId, Long id) {
        return meds.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Medicación no encontrada"));
    }

    private void apply(Medication m, MedicationRequest req) {
        LocalDate start = req.startDate() != null ? req.startDate() : LocalDate.now(clock);
        if (req.endDate() != null && req.endDate().isBefore(start)) {
            throw new BadRequestException("La fecha de fin no puede ser anterior a la de inicio");
        }
        m.setName(req.name().trim());
        m.setDose(req.dose().trim());
        m.getTimes().clear();
        // Normalizamos a minutos (sin segundos) para que coincida con los recordatorios
        req.times().stream().map(t -> t.withSecond(0).withNano(0)).sorted().forEach(m.getTimes()::add);
        m.setStartDate(start);
        m.setEndDate(req.endDate());
        if (req.active() != null) m.setActive(req.active());
        m.setNotes(req.notes() == null || req.notes().isBlank() ? null : req.notes().trim());
    }
}
