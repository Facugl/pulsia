package com.pulsia.reminder;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDateTime;

/** Registro de cada recordatorio para no enviarlo dos veces. */
@Entity
@Table(name = "notification_logs")
@Getter
@Setter
@NoArgsConstructor
public class NotificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationType type;

    @Column(name = "reference_id", nullable = false)
    private Long referenceId;

    /** Fecha y hora local del evento (toma, estudio o turno). */
    @Column(name = "scheduled_for", nullable = false)
    private LocalDateTime scheduledFor;

    @Column(nullable = false)
    private boolean sent;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "last_error")
    private String lastError;
}
