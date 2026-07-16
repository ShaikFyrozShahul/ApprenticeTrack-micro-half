package com.cts.assessment.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.assessment.dto.BulkPublishResponseDTO;
import com.cts.assessment.dto.TradeTestResultResponseDTO;
import com.cts.assessment.entity.TradeTestResult.OverallOutcome;
import com.cts.assessment.entity.TradeTestResult.Status;

public interface TradeTestResultService {

    List<TradeTestResultResponseDTO> compute(Long testID, Long actorUserID);

    TradeTestResultResponseDTO getById(Long finalResultID);

    Page<TradeTestResultResponseDTO> getResults(Long testID, Long traineeID, OverallOutcome overallOutcome,
                                                Boolean reassessmentRequired, Status status, Pageable pageable);

    TradeTestResultResponseDTO publish(Long finalResultID, Long actorUserID);

    BulkPublishResponseDTO bulkPublish(List<Long> finalResultIDs, Long actorUserID);
}