package com.cts.springboot.service;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.BatchCreateRequestDTO;
import com.cts.springboot.dto.BatchResponseDTO;
import com.cts.springboot.dto.BatchStatusUpdateRequestDTO;
import com.cts.springboot.dto.BatchUpdateRequestDTO;
import com.cts.springboot.model.TrainingBatch.Status;

public interface BatchService {

    BatchResponseDTO createBatch(BatchCreateRequestDTO requestDTO);

    BatchResponseDTO getBatchById(Long batchID);

    BatchResponseDTO updateBatch(Long batchID, BatchUpdateRequestDTO requestDTO);

    BatchResponseDTO updateStatus(Long batchID, BatchStatusUpdateRequestDTO requestDTO);

    void deleteBatch(Long batchID);

    Page<BatchResponseDTO> getAllBatches(Long courseID, Status status,
                                         LocalDate fromDate, LocalDate toDate,
                                         Pageable pageable);
}
