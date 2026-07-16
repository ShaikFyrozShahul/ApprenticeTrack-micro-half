package com.cts.springboot.service;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.EmployerCreateRequestDTO;
import com.cts.springboot.dto.EmployerResponseDTO;
import com.cts.springboot.dto.EmployerStatusUpdateRequestDTO;
import com.cts.springboot.dto.EmployerUpdateRequestDTO;
import com.cts.springboot.exception.ActivePlacementsExistException;
import com.cts.springboot.exception.DuplicateEmployerException;
import com.cts.springboot.exception.EmployerNotFoundException;
import com.cts.springboot.exception.InvalidStatusTransitionException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.Employer;
import com.cts.springboot.model.Employer.Status;
import com.cts.springboot.model.Placement;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.EmployerRepository;
import com.cts.springboot.repository.PlacementRepository;

@Service
public class EmployerServiceImpl implements EmployerService {

    private final EmployerRepository employerRepository;
    private final PlacementRepository placementRepository;
    private final AuditLogRepository auditLogRepository;

    public EmployerServiceImpl(EmployerRepository employerRepository,
                                PlacementRepository placementRepository,
                                AuditLogRepository auditLogRepository) {
        this.employerRepository = employerRepository;
        this.placementRepository = placementRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional
    public EmployerResponseDTO registerEmployer(EmployerCreateRequestDTO dto) {
        if (employerRepository.existsByCompanyNameAndIndustrySector(
                dto.getCompanyName(), dto.getIndustrySector())) {
            throw new DuplicateEmployerException("Employer '" + dto.getCompanyName() +
                    "' already registered in sector '" + dto.getIndustrySector() + "'");
        }
        Employer employer = Employer.builder()
                .companyName(dto.getCompanyName()).industrySector(dto.getIndustrySector())
                .address(dto.getAddress()).contactPerson(dto.getContactPerson())
                .apprenticeshipCapacity(dto.getApprenticeshipCapacity())
                .registrationDate(LocalDate.now()).status(Status.Active).build();
        Employer saved = employerRepository.save(employer);
        auditLogRepository.save(AuditLog.builder()
                .userID(0L).action("EmployerRegistered").module("EmployerRegistration").build());
        return toResponseDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public EmployerResponseDTO getEmployerById(Long employerID) {
        return toResponseDTO(findEmployer(employerID));
    }

    @Override
    @Transactional
    public EmployerResponseDTO updateEmployer(Long employerID, EmployerUpdateRequestDTO dto) {
        Employer employer = findEmployer(employerID);
        employer.setAddress(dto.getAddress());
        employer.setContactPerson(dto.getContactPerson());
        employer.setApprenticeshipCapacity(dto.getApprenticeshipCapacity());
        employer.setIndustrySector(dto.getIndustrySector());
        Employer updated = employerRepository.save(employer);
        auditLogRepository.save(AuditLog.builder()
                .userID(0L).action("EmployerUpdated").module("EmployerRegistration").build());
        return toResponseDTO(updated);
    }

    @Override
    @Transactional
    public EmployerResponseDTO updateStatus(Long employerID, EmployerStatusUpdateRequestDTO dto) {
        Employer employer = findEmployer(employerID);
        Status current = employer.getStatus();
        Status target = dto.getStatus();
        validateStatusTransition(current, target, employerID);
        employer.setStatus(target);
        Employer updated = employerRepository.save(employer);
        auditLogRepository.save(AuditLog.builder()
                .userID(0L)
                .action("EmployerStatusChanged: " + current + " -> " + target)
                .module("EmployerRegistration").build());
        return toResponseDTO(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EmployerResponseDTO> getAllEmployers(Status status, String industrySector,
                                                     String companyName, Pageable pageable) {
        return employerRepository.findAllWithFilters(status, industrySector, companyName, pageable)
                .map(this::toResponseDTO);
    }

    private Employer findEmployer(Long employerID) {
        return employerRepository.findById(employerID)
                .orElseThrow(() -> new EmployerNotFoundException(
                        "Employer not found with ID: " + employerID));
    }

    private void validateStatusTransition(Status current, Status target, Long employerID) {
        if (current == Status.Deregistered) {
			throw new InvalidStatusTransitionException("Deregistered employers cannot change status.");
		}
        if (current == Status.Active && target == Status.Deregistered) {
			throw new InvalidStatusTransitionException("Employer must be Suspended before Deregistration.");
		}
        if (target == Status.Deregistered) {
            if (placementRepository.existsByEmployerIDAndStatus(employerID, Placement.Status.Active)) {
				throw new ActivePlacementsExistException(
                        "Employer cannot be deregistered while active placements exist.");
			}
        }
        if (current == target) {
			throw new InvalidStatusTransitionException("Employer is already in '" + current + "' status.");
		}
    }

    private EmployerResponseDTO toResponseDTO(Employer e) {
        return EmployerResponseDTO.builder()
                .employerID(e.getEmployerID()).companyName(e.getCompanyName())
                .industrySector(e.getIndustrySector()).address(e.getAddress())
                .contactPerson(e.getContactPerson())
                .apprenticeshipCapacity(e.getApprenticeshipCapacity())
                .registrationDate(e.getRegistrationDate()).status(e.getStatus()).build();
    }
}