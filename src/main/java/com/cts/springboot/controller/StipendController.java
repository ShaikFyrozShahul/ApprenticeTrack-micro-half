package com.cts.springboot.controller;

import java.security.Principal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.cts.springboot.dto.BulkApproveResponseDTO;
import com.cts.springboot.dto.StipendBulkApproveRequestDTO;
import com.cts.springboot.dto.StipendCalculateRequestDTO;
import com.cts.springboot.dto.StipendDisbursementResponseDTO;
import com.cts.springboot.model.StipendDisbursement.Status;
import com.cts.springboot.service.StipendService;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/stipend-disbursements")
@SecurityRequirement(name = "bearerAuth")
public class StipendController {

    private final StipendService stipendService;

    public StipendController(StipendService stipendService) {
        this.stipendService = stipendService;
    }

    @PostMapping("/calculate")
    public ResponseEntity<StipendDisbursementResponseDTO> calculate(
            @Valid @RequestBody StipendCalculateRequestDTO requestDTO,
            Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(stipendService.calculate(requestDTO, principal.getName()));
    }

    @GetMapping
    public ResponseEntity<Page<StipendDisbursementResponseDTO>> getDisbursements(
            @RequestParam(required = false) Long traineeID,
            @RequestParam(required = false) Long placementID,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Status status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "disbursementID,desc") String sort) {
        String[] sp = sort.split(",");
        Sort.Direction dir = sp.length > 1 && sp[1].equalsIgnoreCase("asc")
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(dir, sp[0]));
        return ResponseEntity.ok(
                stipendService.getDisbursements(traineeID, placementID, month, year, status, pageable));
    }

    @PutMapping("/{id}/approve")
    public ResponseEntity<StipendDisbursementResponseDTO> approve(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok(stipendService.approve(id, principal.getName()));
    }

    @PutMapping("/{id}/disburse")
    public ResponseEntity<StipendDisbursementResponseDTO> disburse(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok(stipendService.disburse(id, principal.getName()));
    }

    @PutMapping("/bulk-approve")
    public ResponseEntity<BulkApproveResponseDTO> bulkApprove(
            @Valid @RequestBody StipendBulkApproveRequestDTO requestDTO,
            Principal principal) {
        return ResponseEntity.ok(
                stipendService.bulkApprove(requestDTO.getDisbursementIDs(), principal.getName()));
    }
}
