package com.cts.springboot.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.cts.springboot.model.Reassessment;

@Repository
public interface ReassessmentRepository extends JpaRepository<Reassessment, Long> {

    List<Reassessment> findByTraineeIDAndOriginalTestIDOrderByAttemptNumberAsc(
            Long traineeID, Long originalTestID);

    long countByTraineeIDAndOriginalTestID(Long traineeID, Long originalTestID);

    Optional<Reassessment> findByNewTestID(Long newTestID);
}
