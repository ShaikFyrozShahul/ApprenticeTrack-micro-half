package com.cts.springboot.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "trade_courses")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TradeCourse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long courseID;

    @Column(nullable = false)
    private String courseName;

    @Column(nullable = false)
    private String tradeCode;

    @Column(nullable = false)
    private String sector;

    private Integer durationWeeks;
    private Integer classroomWeeks;
    private Integer ojtWeeks;

    @Enumerated(EnumType.STRING)
    private QualificationLevel qualificationLevel;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private Status status = Status.Active;

    public enum QualificationLevel {
        Level1, Level2, Level3, Level4
    }

    public enum Status {
        Active, Discontinued
    }
}
