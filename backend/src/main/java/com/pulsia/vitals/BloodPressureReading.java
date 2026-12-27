package com.pulsia.vitals;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "blood_pressure_readings")
@Getter
@Setter
@NoArgsConstructor
public class BloodPressureReading {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private short systolic;

    @Column(nullable = false)
    private short diastolic;

    @Column(name = "measured_at", nullable = false)
    private LocalDateTime measuredAt;

    private String notes;
}
