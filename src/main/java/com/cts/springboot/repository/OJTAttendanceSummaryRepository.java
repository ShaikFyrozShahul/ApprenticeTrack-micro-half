package com.cts.springboot.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.cts.springboot.model.OJTAttendanceSummary;
import com.cts.springboot.model.OJTAttendanceSummary.Status;

@Repository
public interface OJTAttendanceSummaryRepository extends JpaRepository<OJTAttendanceSummary, Long> {

    Optional<OJTAttendanceSummary> findByPlacementIDAndMonthAndYearAndStatus(
            Long placementID, Integer month, Integer year, Status status);
}
