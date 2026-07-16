package com.cts.springboot.service;

import java.time.LocalDate;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.VacancyCreateRequestDTO;
import com.cts.springboot.dto.VacancyResponseDTO;
import com.cts.springboot.dto.VacancyUpdateRequestDTO;
import com.cts.springboot.exception.EmployerNotActiveException;
import com.cts.springboot.exception.EmployerNotFoundException;
import com.cts.springboot.exception.VacancyAlreadyFilledException;
import com.cts.springboot.exception.VacancyExpiredException;
import com.cts.springboot.exception.VacancyNotFoundException;
import com.cts.springboot.model.ApprenticeshipVacancy;
import com.cts.springboot.model.ApprenticeshipVacancy.Status;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.Employer;
import com.cts.springboot.repository.ApprenticeshipVacancyRepository;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.EmployerRepository;

@Service
public class VacancyServiceImpl implements VacancyService {

    private static final Logger log = Logger.getLogger(VacancyServiceImpl.class.getName());

    private final ApprenticeshipVacancyRepository vacancyRepository;
    private final EmployerRepository employerRepository;
    private final AuditLogRepository auditLogRepository;

    @Value("${vacancy.expiry-days:90}")
    private int expiryDays;

    public VacancyServiceImpl(ApprenticeshipVacancyRepository vacancyRepository,
                               EmployerRepository employerRepository,
                               AuditLogRepository auditLogRepository) {
        this.vacancyRepository = vacancyRepository;
        this.employerRepository = employerRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional
    public VacancyResponseDTO createVacancy(VacancyCreateRequestDTO dto) {
        Employer employer = findActiveEmployer(dto.getEmployerID());
        ApprenticeshipVacancy vacancy = ApprenticeshipVacancy.builder()
                .employerID(dto.getEmployerID()).tradeRequired(dto.getTradeRequired())
                .vacancyCount(dto.getVacancyCount()).stipendOffered(dto.getStipendOffered())
                .postedDate(LocalDate.now()).filledCount(0).status(Status.Open).build();
        ApprenticeshipVacancy saved = vacancyRepository.save(vacancy);
        auditLogRepository.save(AuditLog.builder()
                .userID(employer.getEmployerID())
                .action("VacancyCreated: " + saved.getTradeRequired() + " [VacancyID=" + saved.getVacancyID() + "]")
                .module("VacancyManagement").build());
        return toResponseDTO(saved, employer.getCompanyName());
    }

    @Override
    @Transactional(readOnly = true)
    public VacancyResponseDTO getVacancyById(Long vacancyID) {
        ApprenticeshipVacancy vacancy = findVacancy(vacancyID);
        Employer employer = findEmployerById(vacancy.getEmployerID());
        return toResponseDTO(vacancy, employer.getCompanyName());
    }

    @Override
    @Transactional
    public VacancyResponseDTO updateVacancy(Long vacancyID, VacancyUpdateRequestDTO dto) {
        ApprenticeshipVacancy vacancy = findVacancy(vacancyID);
        if (vacancy.getStatus() == Status.Expired) {
			throw new VacancyExpiredException("Expired vacancies cannot be updated. VacancyID: " + vacancyID);
		}
        if (vacancy.getStatus() == Status.Filled) {
			throw new VacancyAlreadyFilledException("Filled vacancies cannot be updated. VacancyID: " + vacancyID);
		}
        vacancy.setTradeRequired(dto.getTradeRequired());
        vacancy.setVacancyCount(dto.getVacancyCount());
        vacancy.setStipendOffered(dto.getStipendOffered());
        vacancy.recalculateStatus();
        ApprenticeshipVacancy updated = vacancyRepository.save(vacancy);
        Employer employer = findEmployerById(updated.getEmployerID());
        auditLogRepository.save(AuditLog.builder()
                .userID(employer.getEmployerID())
                .action("VacancyUpdated: [VacancyID=" + updated.getVacancyID() + "]")
                .module("VacancyManagement").build());
        return toResponseDTO(updated, employer.getCompanyName());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<VacancyResponseDTO> getAllVacancies(Long employerID, String tradeRequired,
                                                    Status status, LocalDate fromDate,
                                                    LocalDate toDate, Pageable pageable) {
        return vacancyRepository
                .findAllWithFilters(employerID, tradeRequired, status, fromDate, toDate, pageable)
                .map(v -> toResponseDTO(v, findEmployerById(v.getEmployerID()).getCompanyName()));
    }

    @Override
    @Transactional
    public int expireOldVacancies() {
        LocalDate threshold = LocalDate.now().minusDays(expiryDays);
        List<ApprenticeshipVacancy> candidates = vacancyRepository.findExpiredCandidates(threshold);
        if (candidates.isEmpty()) {
            log.info("VacancyExpiry: no vacancies to expire.");
            return 0;
        }
        List<Long> ids = candidates.stream()
                .map(v -> v.getVacancyID()).collect(Collectors.toList());
        int count = vacancyRepository.bulkExpire(ids);
        log.info("VacancyExpiry: " + count + " vacancies expired (threshold=" + threshold + ")");
        auditLogRepository.save(AuditLog.builder()
                .userID(0L)
                .action("BulkVacancyExpired: count=" + count + ", threshold=" + threshold)
                .module("VacancyManagement").build());
        return count;
    }

    private Employer findActiveEmployer(Long employerID) {
        Employer employer = findEmployerById(employerID);
        if (employer.getStatus() != Employer.Status.Active) {
			throw new EmployerNotActiveException(
                    "Only Active employers can post vacancies. Employer status: " + employer.getStatus());
		}
        return employer;
    }

    private Employer findEmployerById(Long employerID) {
        return employerRepository.findById(employerID)
                .orElseThrow(() -> new EmployerNotFoundException("Employer not found with ID: " + employerID));
    }

    private ApprenticeshipVacancy findVacancy(Long vacancyID) {
        return vacancyRepository.findById(vacancyID)
                .orElseThrow(() -> new VacancyNotFoundException("Vacancy not found with ID: " + vacancyID));
    }

    private VacancyResponseDTO toResponseDTO(ApprenticeshipVacancy v, String companyName) {
        return VacancyResponseDTO.builder()
                .vacancyID(v.getVacancyID()).employerID(v.getEmployerID())
                .companyName(companyName).tradeRequired(v.getTradeRequired())
                .vacancyCount(v.getVacancyCount()).stipendOffered(v.getStipendOffered())
                .postedDate(v.getPostedDate()).filledCount(v.getFilledCount())
                .status(v.getStatus()).build();
    }
}