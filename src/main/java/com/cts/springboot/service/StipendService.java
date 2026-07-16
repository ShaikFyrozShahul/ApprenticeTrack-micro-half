package com.cts.springboot.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.BulkApproveResponseDTO;
import com.cts.springboot.dto.StipendCalculateRequestDTO;
import com.cts.springboot.dto.StipendDisbursementResponseDTO;
import com.cts.springboot.model.StipendDisbursement.Status;

public interface StipendService {

    StipendDisbursementResponseDTO calculate(StipendCalculateRequestDTO dto, String actorEmail);

    Page<StipendDisbursementResponseDTO> getDisbursements(Long traineeID, Long placementID,
                                                          Integer month, Integer year, Status status,
                                                          Pageable pageable);

    StipendDisbursementResponseDTO approve(Long disbursementID, String actorEmail);

    StipendDisbursementResponseDTO disburse(Long disbursementID, String actorEmail);

    BulkApproveResponseDTO bulkApprove(List<Long> disbursementIDs, String actorEmail);
}
