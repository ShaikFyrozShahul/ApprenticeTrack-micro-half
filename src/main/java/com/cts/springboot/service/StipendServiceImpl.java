package com.cts.springboot.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.BulkApproveResponseDTO;
import com.cts.springboot.dto.StipendCalculateRequestDTO;
import com.cts.springboot.dto.StipendDisbursementResponseDTO;
import com.cts.springboot.exception.DuplicateStipendDisbursementException;
import com.cts.springboot.exception.InvalidStipendStatusTransitionException;
import com.cts.springboot.exception.NoApprovedAttendanceException;
import com.cts.springboot.exception.PlacementNotFoundException;
import com.cts.springboot.exception.StipendDisbursementNotFoundException;
import com.cts.springboot.exception.UserNotFoundException;
import com.cts.springboot.exception.VacancyNotFoundException;
import com.cts.springboot.model.ApprenticeshipVacancy;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.OJTAttendanceSummary;
import com.cts.springboot.model.Placement;
import com.cts.springboot.model.StipendDisbursement;
import com.cts.springboot.model.StipendDisbursement.Status;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.ApprenticeshipVacancyRepository;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.OJTAttendanceSummaryRepository;
import com.cts.springboot.repository.PlacementRepository;
import com.cts.springboot.repository.StipendDisbursementRepository;
import com.cts.springboot.repository.UserRepository;

@Service
public class StipendServiceImpl implements StipendService {

    private static final String MODULE = "Stipend";

    private final StipendDisbursementRepository stipendRepository;
    private final PlacementRepository placementRepository;
    private final ApprenticeshipVacancyRepository vacancyRepository;
    private final OJTAttendanceSummaryRepository attendanceRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final AuditService auditService;
    private final NotificationDispatcher notificationDispatcher;

    @Value("${stipend.eligibility-threshold-percent:80}")
    private double eligibilityThresholdPercent;

    public StipendServiceImpl(StipendDisbursementRepository stipendRepository,
                              PlacementRepository placementRepository,
                              ApprenticeshipVacancyRepository vacancyRepository,
                              OJTAttendanceSummaryRepository attendanceRepository,
                              UserRepository userRepository,
                              AuditLogRepository auditLogRepository,
                              AuditService auditService,
                              NotificationDispatcher notificationDispatcher) {
        this.stipendRepository = stipendRepository;
        this.placementRepository = placementRepository;
        this.vacancyRepository = vacancyRepository;
        this.attendanceRepository = attendanceRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.auditService = auditService;
        this.notificationDispatcher = notificationDispatcher;
    }

    @Override
    @Transactional
    public StipendDisbursementResponseDTO calculate(StipendCalculateRequestDTO dto, String actorEmail) {
        User actor = findUser(actorEmail);

        Placement placement = placementRepository.findById(dto.getPlacementID())
                .orElseThrow(() -> new PlacementNotFoundException(
                        "Placement not found with ID: " + dto.getPlacementID()));

        if (stipendRepository.existsByTraineeIDAndPlacementIDAndMonthAndYear(
                dto.getTraineeID(), dto.getPlacementID(), dto.getMonth(), dto.getYear())) {
            throw new DuplicateStipendDisbursementException(
                    "A stipend disbursement already exists for TraineeID=" + dto.getTraineeID()
                    + ", PlacementID=" + dto.getPlacementID() + ", Month=" + dto.getMonth()
                    + ", Year=" + dto.getYear());
        }

        OJTAttendanceSummary summary = attendanceRepository
                .findByPlacementIDAndMonthAndYearAndStatus(
                        dto.getPlacementID(), dto.getMonth(), dto.getYear(),
                        OJTAttendanceSummary.Status.Approved)
                .orElseThrow(() -> new NoApprovedAttendanceException(
                        "No approved attendance summary for PlacementID=" + dto.getPlacementID()
                        + ", Month=" + dto.getMonth() + ", Year=" + dto.getYear()));

        double attendancePercent = summary.getAttendancePercent();
        ApprenticeshipVacancy vacancy = vacancyRepository.findById(placement.getVacancyID())
                .orElseThrow(() -> new VacancyNotFoundException(
                        "Vacancy not found with ID: " + placement.getVacancyID()));

        BigDecimal stipendAmount;
        Status status;
        if (attendancePercent < eligibilityThresholdPercent) {
            stipendAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            status = Status.Withheld;
        } else {
            stipendAmount = prorate(vacancy.getStipendOffered(), attendancePercent);
            status = Status.Pending;
        }

        StipendDisbursement disbursement = StipendDisbursement.builder()
                .traineeID(dto.getTraineeID())
                .placementID(dto.getPlacementID())
                .month(dto.getMonth())
                .year(dto.getYear())
                .attendancePercent(attendancePercent)
                .stipendAmount(stipendAmount)
                .status(status)
                .build();
        StipendDisbursement saved = stipendRepository.save(disbursement);

        audit(actor.getUserID(), "StipendCalculated: TraineeID=" + saved.getTraineeID()
                + ", PlacementID=" + saved.getPlacementID() + ", " + saved.getMonth() + "/" + saved.getYear()
                + ", Attendance=" + attendancePercent + "%, Amount=" + stipendAmount
                + ", Status=" + status + " [DisbursementID=" + saved.getDisbursementID() + "]");

        String message = status == Status.Withheld
                ? "Your stipend for " + saved.getMonth() + "/" + saved.getYear()
                        + " was withheld due to attendance below the eligibility threshold."
                : "Your stipend for " + saved.getMonth() + "/" + saved.getYear()
                        + " has been calculated: " + stipendAmount + ".";
        notificationDispatcher.notifyTrainee(saved.getTraineeID(), message,
                com.cts.springboot.model.Notification.Category.Stipend);

        return toResponseDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StipendDisbursementResponseDTO> getDisbursements(Long traineeID, Long placementID,
                                                                 Integer month, Integer year, Status status,
                                                                 Pageable pageable) {
        return stipendRepository.findAllWithFilters(traineeID, placementID, month, year, status, pageable)
                .map(this::toResponseDTO);
    }

    @Override
    @Transactional
    public StipendDisbursementResponseDTO approve(Long disbursementID, String actorEmail) {
        User actor = findUser(actorEmail);
        StipendDisbursement disbursement = findDisbursement(disbursementID);
        doApprove(disbursement, actor);
        return toResponseDTO(disbursement);
    }

    @Override
    @Transactional
    public StipendDisbursementResponseDTO disburse(Long disbursementID, String actorEmail) {
        User actor = findUser(actorEmail);
        StipendDisbursement disbursement = findDisbursement(disbursementID);

        if (disbursement.getStatus() != Status.Approved) {
            throw new InvalidStipendStatusTransitionException(
                    "Only Approved disbursements can be disbursed. Current status: "
                    + disbursement.getStatus() + ". DisbursementID: " + disbursementID);
        }
        disbursement.setStatus(Status.Disbursed);
        disbursement.setDisbursedDate(LocalDate.now());
        stipendRepository.save(disbursement);

        audit(actor.getUserID(), "StipendDisbursed: [DisbursementID=" + disbursementID + "]");
        notificationDispatcher.notifyTrainee(disbursement.getTraineeID(),
                "Your stipend (ID " + disbursementID + ") has been disbursed on " + disbursement.getDisbursedDate() + ".",
                com.cts.springboot.model.Notification.Category.Stipend);
        return toResponseDTO(disbursement);
    }

    @Override
    @Transactional
    public BulkApproveResponseDTO bulkApprove(List<Long> disbursementIDs, String actorEmail) {
        User actor = findUser(actorEmail);
        BulkApproveResponseDTO response = new BulkApproveResponseDTO();
        response.setTotalRequested(disbursementIDs.size());

        for (Long id : disbursementIDs) {
            try {
                StipendDisbursement disbursement = findDisbursement(id);
                doApprove(disbursement, actor);
                response.addApproved(id);
            } catch (RuntimeException ex) {
                response.addFailed(id, ex.getMessage());
            }
        }
        return response;
    }

    // ── Core ─────────────────────────────────────────────────────────────────
    private void doApprove(StipendDisbursement disbursement, User actor) {
        if (disbursement.getStatus() != Status.Pending) {
            throw new InvalidStipendStatusTransitionException(
                    "Only Pending disbursements can be approved. Current status: "
                    + disbursement.getStatus() + ". DisbursementID: " + disbursement.getDisbursementID());
        }
        disbursement.setStatus(Status.Approved);
        stipendRepository.save(disbursement);
        auditService.record(actor.getUserID(), "StipendApproved", MODULE,
                "Stipend approved. DisbursementID=" + disbursement.getDisbursementID()
                + ", TraineeID=" + disbursement.getTraineeID()
                + ", Amount=" + disbursement.getStipendAmount());
        notificationDispatcher.notifyTrainee(disbursement.getTraineeID(),
                "Your stipend (ID " + disbursement.getDisbursementID() + ") has been approved.",
                com.cts.springboot.model.Notification.Category.Stipend);
    }

    /** Full stipend at 100%+, otherwise prorated by attendance percent. */
    private BigDecimal prorate(BigDecimal stipendOffered, double attendancePercent) {
        if (attendancePercent >= 100.0) {
            return stipendOffered.setScale(2, RoundingMode.HALF_UP);
        }
        return stipendOffered
                .multiply(BigDecimal.valueOf(attendancePercent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    // ── Lookups & mapping ────────────────────────────────────────────────────
    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found with email: " + email));
    }

    private StipendDisbursement findDisbursement(Long disbursementID) {
        return stipendRepository.findById(disbursementID)
                .orElseThrow(() -> new StipendDisbursementNotFoundException(
                        "Stipend disbursement not found with ID: " + disbursementID));
    }

    private void audit(Long userID, String action) {
        auditLogRepository.save(AuditLog.builder()
                .userID(userID).action(action).module(MODULE).build());
    }

    private StipendDisbursementResponseDTO toResponseDTO(StipendDisbursement s) {
        return StipendDisbursementResponseDTO.builder()
                .disbursementID(s.getDisbursementID())
                .traineeID(s.getTraineeID())
                .placementID(s.getPlacementID())
                .month(s.getMonth())
                .year(s.getYear())
                .attendancePercent(s.getAttendancePercent())
                .stipendAmount(s.getStipendAmount())
                .disbursedDate(s.getDisbursedDate())
                .status(s.getStatus())
                .build();
    }
}
