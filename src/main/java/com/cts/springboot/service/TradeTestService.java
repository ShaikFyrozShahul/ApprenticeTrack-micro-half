package com.cts.springboot.service;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.TradeTestCreateRequestDTO;
import com.cts.springboot.dto.TradeTestResponseDTO;
import com.cts.springboot.dto.TradeTestUpdateRequestDTO;
import com.cts.springboot.model.TradeTest.Status;

public interface TradeTestService {

    TradeTestResponseDTO createTradeTest(TradeTestCreateRequestDTO dto);

    TradeTestResponseDTO getTradeTestById(Long testID);

    Page<TradeTestResponseDTO> getAllTradeTests(Long courseID, Long batchID, Long assessorID,
                                                Status status, LocalDate fromDate, LocalDate toDate,
                                                Pageable pageable);

    TradeTestResponseDTO updateTradeTest(Long testID, TradeTestUpdateRequestDTO dto);

    TradeTestResponseDTO updateStatus(Long testID, Status newStatus);

    /** Assigns or reassigns an assessor to a scheduled trade test. */
    TradeTestResponseDTO assignAssessor(Long testID, Long assessorID);
}
