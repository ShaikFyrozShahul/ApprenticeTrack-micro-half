package com.cts.springboot.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.PlacementCreateRequestDTO;
import com.cts.springboot.dto.PlacementResponseDTO;
import com.cts.springboot.exception.DuplicatePlacementException;
import com.cts.springboot.exception.EmployerNotFoundException;
import com.cts.springboot.exception.InvalidPlacementStatusTransitionException;
import com.cts.springboot.exception.PlacementNotFoundException;
import com.cts.springboot.exception.TraineeNotEligibleException;
import com.cts.springboot.exception.TraineeNotFoundException;
import com.cts.springboot.exception.VacancyNotFoundException;
import com.cts.springboot.exception.VacancyNotOpenException;
import com.cts.springboot.model.ApprenticeshipVacancy;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.CourseEnrollment;
import com.cts.springboot.model.Employer;
import com.cts.springboot.model.Placement;
import com.cts.springboot.model.Placement.Status;
import com.cts.springboot.model.Trainee;
import com.cts.springboot.repository.ApprenticeshipVacancyRepository;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.CourseEnrollmentRepository;
import com.cts.springboot.repository.EmployerRepository;
import com.cts.springboot.repository.PlacementRepository;
import com.cts.springboot.repository.TraineeRepository;

@Service
public class PlacementServiceImpl implements PlacementService {

    private static final String MODULE = "PlacementManagement";

    private final PlacementRepository placementRepository;
    private final TraineeRepository traineeRepository;
    private final ApprenticeshipVacancyRepository vacancyRepository;
    private final EmployerRepository employerRepository;
    private final CourseEnrollmentRepository enrollmentRepository;
    private final AuditLogRepository auditLogRepository;
    private final NotificationDispatcher notificationDispatcher;

    public PlacementServiceImpl(PlacementRepository placementRepository,
                                TraineeRepository traineeRepository,
                                ApprenticeshipVacancyRepository vacancyRepository,
                                EmployerRepository employerRepository,
                                CourseEnrollmentRepository enrollmentRepository,
                                AuditLogRepository auditLogRepository,
                                NotificationDispatcher notificationDispatcher) {
        this.placementRepository = placementRepository;
        this.traineeRepository = traineeRepository;
        this.vacancyRepository = vacancyRepository;
        this.employerRepository = employerRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.auditLogRepository = auditLogRepository;
        this.notificationDispatcher = notificationDispatcher;
    }

    @Override
    @Transactional
    public PlacementResponseDTO createPlacement(PlacementCreateRequestDTO dto) {
        Trainee trainee = findTrainee(dto.getTraineeID());
        ApprenticeshipVacancy vacancy = findVacancy(dto.getVacancyID());
        Employer employer = findEmployer(dto.getEmployerID());

        requireEligibleTrainee(trainee);
        requireOpenVacancy(vacancy);

        if (placementRepository.existsByTraineeIDAndStatus(dto.getTraineeID(), Status.Active)) {
            throw new DuplicatePlacementException(
                    "Trainee already has an active placement. TraineeID: " + dto.getTraineeID());
        }

        LocalDate placementDate = dto.getPlacementDate() != null
                ? dto.getPlacementDate() : LocalDate.now();

        Placement placement = Placement.builder()
                .traineeID(dto.getTraineeID())
                .vacancyID(dto.getVacancyID())
                .employerID(dto.getEmployerID())
                .placementDate(placementDate)
                .supervisorName(dto.getSupervisorName())
                .supervisorPhone(dto.getSupervisorPhone())
                .status(Status.Active)
                .build();
        Placement saved = placementRepository.save(placement);

        // Increment the vacancy's filled count and recompute its status.
        vacancy.setFilledCount(vacancy.getFilledCount() + 1);
        vacancy.recalculateStatus();
        vacancyRepository.save(vacancy);

        // Move the trainee's enrollment(s) into OJTInProgress.
        promoteEnrollmentsToOjt(dto.getTraineeID());

        auditLogRepository.save(AuditLog.builder()
                .userID(saved.getTraineeID())
                .action("PlacementCreated: TraineeID=" + saved.getTraineeID()
                        + ", VacancyID=" + saved.getVacancyID() + ", EmployerID=" + saved.getEmployerID()
                        + " [PlacementID=" + saved.getPlacementID() + "]")
                .module(MODULE).build());

        notificationDispatcher.notifyTrainee(saved.getTraineeID(),
                "You have been matched to a placement with " + employer.getCompanyName() + ".",
                com.cts.springboot.model.Notification.Category.Placement);

        return toResponseDTO(saved, trainee.getName(), employer.getCompanyName());
    }

    @Override
    @Transactional(readOnly = true)
    public PlacementResponseDTO getPlacementById(Long placementID) {
        Placement placement = findPlacement(placementID);
        return toResponseDTO(placement,
                resolveTraineeName(placement.getTraineeID()),
                resolveEmployerName(placement.getEmployerID()));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PlacementResponseDTO> getAllPlacements(Long traineeID, Long employerID,
                                                       Long vacancyID, Status status, Pageable pageable) {
        return placementRepository
                .findAllWithFilters(traineeID, employerID, vacancyID, status, pageable)
                .map(p -> toResponseDTO(p,
                        resolveTraineeName(p.getTraineeID()),
                        resolveEmployerName(p.getEmployerID())));
    }

    @Override
    @Transactional
    public PlacementResponseDTO updateStatus(Long placementID, Status newStatus) {
        Placement placement = findPlacement(placementID);
        Status current = placement.getStatus();

        if (current != Status.Active
                || (newStatus != Status.Completed && newStatus != Status.Terminated)) {
            throw new InvalidPlacementStatusTransitionException(
                    "Invalid status transition: " + current + " → " + newStatus
                    + ". Only Active → Completed or Active → Terminated is allowed. PlacementID: " + placementID);
        }

        placement.setStatus(newStatus);
        Placement updated = placementRepository.save(placement);

        // Terminating frees up the vacancy slot.
        if (newStatus == Status.Terminated) {
            vacancyRepository.findById(updated.getVacancyID()).ifPresent(vacancy -> {
                vacancy.setFilledCount(Math.max(0, vacancy.getFilledCount() - 1));
                vacancy.recalculateStatus();
                vacancyRepository.save(vacancy);
            });
        }

        auditLogRepository.save(AuditLog.builder()
                .userID(updated.getTraineeID())
                .action("PlacementStatusChanged: " + current + " → " + newStatus
                        + " [PlacementID=" + updated.getPlacementID() + "]")
                .module(MODULE).build());

        notificationDispatcher.notifyTrainee(updated.getTraineeID(),
                "Your placement status changed to " + newStatus + ".",
                com.cts.springboot.model.Notification.Category.Placement);

        return toResponseDTO(updated,
                resolveTraineeName(updated.getTraineeID()),
                resolveEmployerName(updated.getEmployerID()));
    }

    // ── Business rules ───────────────────────────────────────────────────────
    private void requireEligibleTrainee(Trainee trainee) {
        boolean eligible = trainee.getStatus() == Trainee.Status.Active
                || enrollmentRepository.existsByTraineeIDAndStatus(
                        trainee.getTraineeID(), CourseEnrollment.Status.OJTInProgress);
        if (!eligible) {
            throw new TraineeNotEligibleException(
                    "Trainee is not eligible for placement (requires Active status or an "
                    + "OJTInProgress enrollment). TraineeID: " + trainee.getTraineeID());
        }
    }

    private void requireOpenVacancy(ApprenticeshipVacancy vacancy) {
        if (vacancy.getStatus() != ApprenticeshipVacancy.Status.Open
                && vacancy.getStatus() != ApprenticeshipVacancy.Status.PartiallyFilled) {
            throw new VacancyNotOpenException(
                    "Vacancy is not open for placement (status " + vacancy.getStatus()
                    + "). VacancyID: " + vacancy.getVacancyID());
        }
    }

    private void promoteEnrollmentsToOjt(Long traineeID) {
        List<CourseEnrollment> enrollments = enrollmentRepository.findByTraineeID(traineeID);
        for (CourseEnrollment e : enrollments) {
            if (e.getStatus() == CourseEnrollment.Status.Enrolled) {
                e.setStatus(CourseEnrollment.Status.OJTInProgress);
                enrollmentRepository.save(e);
            }
        }
    }

    // ── Lookups ────────────────────────────────────────────────────────────────
    private Trainee findTrainee(Long traineeID) {
        return traineeRepository.findById(traineeID)
                .orElseThrow(() -> new TraineeNotFoundException("Trainee not found with ID: " + traineeID));
    }

    private ApprenticeshipVacancy findVacancy(Long vacancyID) {
        return vacancyRepository.findById(vacancyID)
                .orElseThrow(() -> new VacancyNotFoundException("Vacancy not found with ID: " + vacancyID));
    }

    private Employer findEmployer(Long employerID) {
        return employerRepository.findById(employerID)
                .orElseThrow(() -> new EmployerNotFoundException("Employer not found with ID: " + employerID));
    }

    private Placement findPlacement(Long placementID) {
        return placementRepository.findById(placementID)
                .orElseThrow(() -> new PlacementNotFoundException("Placement not found with ID: " + placementID));
    }

    private String resolveTraineeName(Long traineeID) {
        return traineeRepository.findById(traineeID).map(Trainee::getName).orElse(null);
    }

    private String resolveEmployerName(Long employerID) {
        return employerRepository.findById(employerID).map(Employer::getCompanyName).orElse(null);
    }

    private PlacementResponseDTO toResponseDTO(Placement p, String traineeName, String employerName) {
        return PlacementResponseDTO.builder()
                .placementID(p.getPlacementID())
                .traineeID(p.getTraineeID())
                .traineeName(traineeName)
                .vacancyID(p.getVacancyID())
                .employerID(p.getEmployerID())
                .employerName(employerName)
                .placementDate(p.getPlacementDate())
                .supervisorName(p.getSupervisorName())
                .supervisorPhone(p.getSupervisorPhone())
                .status(p.getStatus())
                .build();
    }
}
