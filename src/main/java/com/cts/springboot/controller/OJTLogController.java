package com.cts.springboot.controller;

import java.security.Principal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.cts.springboot.dto.BulkApproveResponseDTO;
import com.cts.springboot.dto.OJTLogBulkApproveRequestDTO;
import com.cts.springboot.dto.OJTLogRejectRequestDTO;
import com.cts.springboot.dto.OJTLogResponseDTO;
import com.cts.springboot.model.OJTLog.Status;
import com.cts.springboot.service.OJTLogService;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/ojt-logs")
@SecurityRequirement(name = "bearerAuth")
public class OJTLogController {

    private final OJTLogService ojtLogService;

    public OJTLogController(OJTLogService ojtLogService) {
        this.ojtLogService = ojtLogService;
    }

    @PutMapping("/{id}/approve")
    public ResponseEntity<OJTLogResponseDTO> approve(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok(ojtLogService.approve(id, principal.getName()));
    }

    @PutMapping("/{id}/reject")
    public ResponseEntity<OJTLogResponseDTO> reject(
            @PathVariable Long id,
            @Valid @RequestBody OJTLogRejectRequestDTO requestDTO,
            Principal principal) {
        return ResponseEntity.ok(
                ojtLogService.reject(id, requestDTO.getRejectionReason(), principal.getName()));
    }

    @PutMapping("/bulk-approve")
    public ResponseEntity<BulkApproveResponseDTO> bulkApprove(
            @Valid @RequestBody OJTLogBulkApproveRequestDTO requestDTO,
            Principal principal) {
        return ResponseEntity.ok(
                ojtLogService.bulkApprove(requestDTO.getLogIDs(), principal.getName()));
    }

    @GetMapping
    public ResponseEntity<Page<OJTLogResponseDTO>> getLogs(
            @RequestParam(required = false) Status status,
            @RequestParam(required = false) Long placementId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "logDate,desc") String sort) {
        String[] sp = sort.split(",");
        Sort.Direction dir = sp.length > 1 && sp[1].equalsIgnoreCase("asc")
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(dir, sp[0]));
        return ResponseEntity.ok(ojtLogService.getLogs(status, placementId, pageable));
    }
}
