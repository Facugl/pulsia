package com.pulsia.medication;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MedicationLogRepository extends JpaRepository<MedicationLog, Long> {

    List<MedicationLog> findByMedicationIdInAndDateBetween(Collection<Long> medicationIds, LocalDate from, LocalDate to);

    Optional<MedicationLog> findByMedicationIdAndDateAndScheduledTime(Long medicationId, LocalDate date, LocalTime time);
}
