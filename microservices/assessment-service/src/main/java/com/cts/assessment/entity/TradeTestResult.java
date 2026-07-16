package com.cts.assessment.entity;

import java.time.LocalDate;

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
@Table(name = "trade_test_results")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TradeTestResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long finalResultID;

    @Column(nullable = false)
    private Long testID;

    @Column(nullable = false)
    private Long traineeID;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OverallOutcome overallOutcome;

    @Column(nullable = false)
    @Builder.Default
    private Boolean reassessmentRequired = false;

    private LocalDate publishedDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private Status status = Status.Draft;

    public enum OverallOutcome {
        Pass, Fail, Absent
    }

    public enum Status {
        Draft, Published
    }
}