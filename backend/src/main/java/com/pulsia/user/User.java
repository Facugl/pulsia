package com.pulsia.user;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalTime;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String name;

    @Column(name = "telegram_chat_id", unique = true)
    private Long telegramChatId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    /** Los JWT emitidos antes de este instante ya no valen (se cambió la contraseña). */
    @Column(name = "credentials_changed_at")
    private Instant credentialsChangedAt;

    // ---- Recordatorios de medición (null = desactivado) ----
    @Column(name = "bp_reminder_time")
    private LocalTime bpReminderTime;

    @Column(name = "glucose_reminder_time")
    private LocalTime glucoseReminderTime;

    // ---- Objetivos indicados por el médico (null = usar referencias generales) ----
    @Column(name = "target_systolic")
    private Short targetSystolic;

    @Column(name = "target_diastolic")
    private Short targetDiastolic;

    @Column(name = "target_glucose_fasting")
    private Short targetGlucoseFasting;

    @Column(name = "target_glucose_after_meal")
    private Short targetGlucoseAfterMeal;
}
