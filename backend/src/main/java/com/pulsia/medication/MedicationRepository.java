package com.pulsia.medication;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MedicationRepository extends JpaRepository<Medication, Long> {

    List<Medication> findByUserIdOrderByNameAsc(Long userId);

    Optional<Medication> findByIdAndUserId(Long id, Long userId);

    /** Medicaciones activas que se solapan con el rango [from, to]. */
    @Query("""
            select distinct m from Medication m
            where m.userId in :userIds and m.active = true
              and m.startDate <= :to and (m.endDate is null or m.endDate >= :from)
            """)
    List<Medication> findActiveOverlapping(@Param("userIds") Collection<Long> userIds,
                                           @Param("from") LocalDate from, @Param("to") LocalDate to);
}
