package com.pulsia.diet;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DietEntryRepository extends JpaRepository<DietEntry, Long> {
    List<DietEntry> findByUserIdAndDateBetweenOrderByDateAscMealTypeAscIdAsc(Long userId, LocalDate from, LocalDate to);

    Optional<DietEntry> findByIdAndUserId(Long id, Long userId);
}
