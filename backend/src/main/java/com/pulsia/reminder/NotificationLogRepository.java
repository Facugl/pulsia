package com.pulsia.reminder;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {
    Optional<NotificationLog> findByTypeAndReferenceIdAndScheduledFor(NotificationType type, Long referenceId,
                                                                      LocalDateTime scheduledFor);

    List<NotificationLog> findByUserId(Long userId);
}
