package com.pulsia.study;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "medical_studies")
@Getter
@Setter
@NoArgsConstructor
public class MedicalStudy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "study_date", nullable = false)
    private LocalDate date;

    @Column(name = "study_time", nullable = false)
    private LocalTime time;

    @Column(nullable = false)
    private String name;

    private String notes;

    @Column(nullable = false)
    private boolean completed;
}
