package com.pulsia.vitals;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface GlucoseReadingRepository extends JpaRepository<GlucoseReading, Long> {
    List<GlucoseReading> findByUserIdAndMeasuredAtBetweenOrderByMeasuredAtDesc(
            Long userId, LocalDateTime from, LocalDateTime to);

    Optional<GlucoseReading> findFirstByUserIdOrderByMeasuredAtDesc(Long userId);

    Optional<GlucoseReading> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndMeasuredAtBetween(Long userId, LocalDateTime from, LocalDateTime to);
}
