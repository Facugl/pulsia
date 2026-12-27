package com.pulsia.appointment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DoctorAppointmentRepository extends JpaRepository<DoctorAppointment, Long> {
    List<DoctorAppointment> findByUserIdAndDateBetweenOrderByDateAscTimeAsc(Long userId, LocalDate from, LocalDate to);

    Optional<DoctorAppointment> findByIdAndUserId(Long id, Long userId);

    List<DoctorAppointment> findByUserIdInAndDateBetweenAndCompletedFalse(Collection<Long> userIds, LocalDate from, LocalDate to);
}
