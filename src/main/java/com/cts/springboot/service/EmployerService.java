package com.cts.springboot.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.EmployerCreateRequestDTO;
import com.cts.springboot.dto.EmployerResponseDTO;
import com.cts.springboot.dto.EmployerStatusUpdateRequestDTO;
import com.cts.springboot.dto.EmployerUpdateRequestDTO;
import com.cts.springboot.model.Employer.Status;

public interface EmployerService {

    EmployerResponseDTO registerEmployer(EmployerCreateRequestDTO requestDTO);

    EmployerResponseDTO getEmployerById(Long employerID);

    EmployerResponseDTO updateEmployer(Long employerID, EmployerUpdateRequestDTO requestDTO);

    EmployerResponseDTO updateStatus(Long employerID, EmployerStatusUpdateRequestDTO requestDTO);

    Page<EmployerResponseDTO> getAllEmployers(Status status, String industrySector,
                                              String companyName, Pageable pageable);
}
