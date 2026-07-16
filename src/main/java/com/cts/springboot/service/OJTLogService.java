package com.cts.springboot.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.BulkApproveResponseDTO;
import com.cts.springboot.dto.OJTLogResponseDTO;
import com.cts.springboot.model.OJTLog.Status;

public interface OJTLogService {

    OJTLogResponseDTO approve(Long logID, String supervisorEmail);

    OJTLogResponseDTO reject(Long logID, String rejectionReason, String supervisorEmail);

    BulkApproveResponseDTO bulkApprove(List<Long> logIDs, String supervisorEmail);

    Page<OJTLogResponseDTO> getLogs(Status status, Long placementID, Pageable pageable);
}
