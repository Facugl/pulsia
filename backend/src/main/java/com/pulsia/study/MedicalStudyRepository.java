package com.pulsia.study;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MedicalStudyRepository extends JpaRepository<MedicalStudy, Long> {
    List<MedicalStudy> findByUserIdAndDateBetweenOrderByDateAscTimeAsc(Long userId, LocalDate from, LocalDate to);

    Optional<MedicalStudy> findByIdAndUserId(Long id, Long userId);

    List<MedicalStudy> findByUserIdInAndDateBetweenAndCompletedFalse(Collection<Long> userIds, LocalDate from, LocalDate to);
}
