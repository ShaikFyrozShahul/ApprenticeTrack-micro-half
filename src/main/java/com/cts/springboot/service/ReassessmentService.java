package com.cts.springboot.service;

import java.util.List;

import com.cts.springboot.dto.ReassessmentCandidateDTO;
import com.cts.springboot.dto.ReassessmentHistoryDTO;
import com.cts.springboot.dto.ReassessmentResponseDTO;
import com.cts.springboot.dto.ReassessmentScheduleRequestDTO;

public interface ReassessmentService {

    /** Trainees flagged for reassessment, optionally filtered by course and batch. */
    List<ReassessmentCandidateDTO> getCandidates(Long courseID, Long batchID);

    /** Schedules a reassessment attempt, creating a new linked trade test. */
    ReassessmentResponseDTO schedule(ReassessmentScheduleRequestDTO requestDTO, String actorEmail);

    /** Full reassessment history for the trainee-test combination of a reassessment. */
    ReassessmentHistoryDTO getHistory(Long reassessmentID);

    /**
     * Recalculates the reassessment test's outcome from its submitted competency results,
     * updating ReassessmentRequired and, on a pass, the trainee's course enrollment.
     */
    ReassessmentResponseDTO recalculate(Long reassessmentID, String actorEmail);
}
