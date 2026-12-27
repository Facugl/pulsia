package com.pulsia.vitals;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface BloodPressureReadingRepository extends JpaRepository<BloodPressureReading, Long> {
    List<BloodPressureReading> findByUserIdAndMeasuredAtBetweenOrderByMeasuredAtDesc(
            Long userId, LocalDateTime from, LocalDateTime to);

    Optional<BloodPressureReading> findFirstByUserIdOrderByMeasuredAtDesc(Long userId);

    Optional<BloodPressureReading> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndMeasuredAtBetween(Long userId, LocalDateTime from, LocalDateTime to);
}
