package com.cts.springboot.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.BulkPublishResponseDTO;
import com.cts.springboot.dto.TradeTestResultResponseDTO;
import com.cts.springboot.model.TradeTestResult.OverallOutcome;
import com.cts.springboot.model.TradeTestResult.Status;

public interface TradeTestResultService {

    List<TradeTestResultResponseDTO> compute(Long testID, String actorEmail);

    TradeTestResultResponseDTO getById(Long finalResultID);

    Page<TradeTestResultResponseDTO> getResults(Long testID, Long traineeID, OverallOutcome overallOutcome,
                                                Boolean reassessmentRequired, Status status, Pageable pageable);

    TradeTestResultResponseDTO publish(Long finalResultID, String actorEmail);

    BulkPublishResponseDTO bulkPublish(List<Long> finalResultIDs, String actorEmail);
}
