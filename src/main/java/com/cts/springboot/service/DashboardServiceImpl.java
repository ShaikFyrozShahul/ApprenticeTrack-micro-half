package com.cts.springboot.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.DashboardMetricDTO;
import com.cts.springboot.dto.DashboardResponseDTO;
import com.cts.springboot.exception.TraineeNotFoundException;
import com.cts.springboot.exception.UserNotFoundException;
import com.cts.springboot.model.ApprenticeshipVacancy;
import com.cts.springboot.model.CourseEnrollment;
import com.cts.springboot.model.Employer;
import com.cts.springboot.model.Placement;
import com.cts.springboot.model.Trainee;
import com.cts.springboot.model.TrainingBatch;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.ApprenticeshipVacancyRepository;
import com.cts.springboot.repository.CourseEnrollmentRepository;
import com.cts.springboot.repository.EmployerRepository;
import com.cts.springboot.repository.PlacementRepository;
import com.cts.springboot.repository.TraineeRepository;
import com.cts.springboot.repository.TrainingBatchRepository;
import com.cts.springboot.repository.UserRepository;

/**
 * Aggregates role-specific summary metrics for the home dashboard.
 *
 * <p>Metrics sourced from not-yet-built modules (OJTLog, OJTAttendanceSummary,
 * TradeTest, CompetencyResult, StipendDisbursement, TradeCertificate,
 * Notification) are emitted with placeholder values and marked with {@code TODO}
 * so they can be wired up as those modules land.
 *
 * <p>Results are cached per user for a configurable TTL
 * ({@code dashboard.cache-ttl-seconds}, default 300s) to keep response time low.
 */
@Service
public class DashboardServiceImpl implements DashboardService {

    private final UserRepository userRepository;
    private final TraineeRepository traineeRepository;
    private final EmployerRepository employerRepository;
    private final TrainingBatchRepository trainingBatchRepository;
    private final PlacementRepository placementRepository;
    private final ApprenticeshipVacancyRepository vacancyRepository;
    private final CourseEnrollmentRepository courseEnrollmentRepository;

    @Value("${dashboard.cache-ttl-seconds:300}")
    private long cacheTtlSeconds;

    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public DashboardServiceImpl(UserRepository userRepository,
                                TraineeRepository traineeRepository,
                                EmployerRepository employerRepository,
                                TrainingBatchRepository trainingBatchRepository,
                                PlacementRepository placementRepository,
                                ApprenticeshipVacancyRepository vacancyRepository,
                                CourseEnrollmentRepository courseEnrollmentRepository) {
        this.userRepository = userRepository;
        this.traineeRepository = traineeRepository;
        this.employerRepository = employerRepository;
        this.trainingBatchRepository = trainingBatchRepository;
        this.placementRepository = placementRepository;
        this.vacancyRepository = vacancyRepository;
        this.courseEnrollmentRepository = courseEnrollmentRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardResponseDTO getDashboard(String email, Long employerID) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found with email: " + email));

        String cacheKey = user.getUserID() + ":" + (employerID == null ? "" : employerID);
        CacheEntry cached = cache.get(cacheKey);
        if (cached != null && !cached.isExpired()) {
            return copyAsCached(cached.response);
        }

        List<DashboardMetricDTO> metrics = switch (user.getRole()) {
            case Trainee          -> traineeMetrics(user);
            case Employer         -> employerMetrics(employerID);
            case Assessor         -> assessorMetrics(user);
            case PlacementOfficer -> placementOfficerMetrics();
            case StipendAdmin     -> stipendAdminMetrics();
            case Admin            -> adminMetrics();
        };

        DashboardResponseDTO response = DashboardResponseDTO.builder()
                .role(user.getRole().name())
                .generatedAt(LocalDateTime.now())
                .cached(false)
                .metrics(metrics)
                .build();

        cache.put(cacheKey, new CacheEntry(response,
                System.currentTimeMillis() + cacheTtlSeconds * 1000L));
        return response;
    }

    // ── Trainee ─────────────────────────────────────────────────────────────
    private List<DashboardMetricDTO> traineeMetrics(User user) {
        Trainee trainee = traineeRepository.findByUserID(user.getUserID())
                .orElseThrow(() -> new TraineeNotFoundException(
                        "Trainee profile not found for userID: " + user.getUserID()));

        List<CourseEnrollment> enrollments = courseEnrollmentRepository.findByTraineeID(trainee.getTraineeID());
        CourseEnrollment active = enrollments.stream()
                .filter(e -> e.getStatus() != CourseEnrollment.Status.Withdrawn
                        && e.getStatus() != CourseEnrollment.Status.Completed)
                .findFirst()
                .orElse(enrollments.isEmpty() ? null : enrollments.get(0));

        Map<String, Object> enrollmentDetails = new LinkedHashMap<>();
        if (active != null) {
            enrollmentDetails.put("enrollmentID", active.getEnrollmentID());
            enrollmentDetails.put("courseID", active.getCourseID());
            enrollmentDetails.put("batchID", active.getBatchID());
            enrollmentDetails.put("status", active.getStatus());
            enrollmentDetails.put("expectedCompletionDate", active.getExpectedCompletionDate());
        }

        List<DashboardMetricDTO> metrics = new ArrayList<>();
        metrics.add(DashboardMetricDTO.of("activeEnrollment", enrollmentDetails));
        // TODO: wire to OJTLog module — consecutive-day submission streak.
        metrics.add(DashboardMetricDTO.of("ojtLogSubmissionStreak", 0));
        // TODO: wire to OJTLog module — logs awaiting employer confirmation.
        metrics.add(DashboardMetricDTO.of("pendingOjtLogs", 0));
        // TODO: wire to CompetencyResult module — units completed / total.
        metrics.add(DashboardMetricDTO.of("competencyProgress", progress(0, 0)));
        // TODO: wire to StipendDisbursement module — disbursed total & count.
        metrics.add(DashboardMetricDTO.of("stipendHistory", stipendSummary()));
        // TODO: wire to TradeCertificate module — issued / pending / none.
        metrics.add(DashboardMetricDTO.of("certificateStatus", "NotAvailable"));
        return metrics;
    }

    // ── Employer ────────────────────────────────────────────────────────────
    private List<DashboardMetricDTO> employerMetrics(Long employerID) {
        List<DashboardMetricDTO> metrics = new ArrayList<>();

        long activeApprentices = 0;
        long placementHistory = 0;
        Map<String, Object> vacancySummary = new LinkedHashMap<>();
        vacancySummary.put("open", 0L);
        vacancySummary.put("filled", 0L);

        // NOTE: the Employer entity is not yet linked to User, so an employer's
        // dashboard can only be scoped when an explicit employerID is supplied.
        if (employerID != null) {
            Employer employer = employerRepository.findById(employerID).orElse(null);
            if (employer != null) {
                activeApprentices = placementRepository
                        .countByEmployerIDAndStatus(employerID, Placement.Status.Active);
                placementHistory = placementRepository.countByEmployerID(employerID);
                vacancySummary.put("open",
                        vacancyRepository.countByEmployerIDAndStatus(employerID, ApprenticeshipVacancy.Status.Open)
                        + vacancyRepository.countByEmployerIDAndStatus(employerID, ApprenticeshipVacancy.Status.PartiallyFilled));
                vacancySummary.put("filled",
                        vacancyRepository.countByEmployerIDAndStatus(employerID, ApprenticeshipVacancy.Status.Filled));
            }
        }

        metrics.add(DashboardMetricDTO.of("activeApprentices", activeApprentices));
        // TODO: wire to OJTLog module — logs awaiting this employer's confirmation.
        metrics.add(DashboardMetricDTO.of("pendingOjtLogConfirmations", 0));
        metrics.add(DashboardMetricDTO.of("vacancySummary", vacancySummary));
        metrics.add(DashboardMetricDTO.of("placementHistory", placementHistory));
        return metrics;
    }

    // ── Assessor ────────────────────────────────────────────────────────────
    private List<DashboardMetricDTO> assessorMetrics(User user) {
        List<DashboardMetricDTO> metrics = new ArrayList<>();
        // TODO: wire to TradeTest module — scheduled tests with a future date.
        metrics.add(DashboardMetricDTO.of("upcomingTradeTests", 0));
        // TODO: wire to CompetencyResult module — results awaiting entry.
        metrics.add(DashboardMetricDTO.of("pendingResultEntries", 0));
        // TODO: wire to TradeTest module — assessments completed this month.
        metrics.add(DashboardMetricDTO.of("completedAssessmentsThisMonth", 0));
        return metrics;
    }

    // ── Placement Officer ─────────────────────────────────────────────────────
    private List<DashboardMetricDTO> placementOfficerMetrics() {
        long totalTrainees = traineeRepository.count();
        long activePlacements = placementRepository.countByStatus(Placement.Status.Active);
        long placedTrainees = placementRepository.countDistinctPlacedTrainees();
        long activeTrainees = traineeRepository.countByStatus(Trainee.Status.Active);
        long unmatchedTrainees = Math.max(0, activeTrainees - placedTrainees);
        long openVacancies = vacancyRepository.countByStatus(ApprenticeshipVacancy.Status.Open)
                + vacancyRepository.countByStatus(ApprenticeshipVacancy.Status.PartiallyFilled);

        List<DashboardMetricDTO> metrics = new ArrayList<>();
        metrics.add(DashboardMetricDTO.of("totalActivePlacements", activePlacements));
        metrics.add(DashboardMetricDTO.of("unmatchedTrainees", unmatchedTrainees));
        metrics.add(DashboardMetricDTO.of("openVacancies", openVacancies));
        metrics.add(DashboardMetricDTO.of("placementRate", percentage(placedTrainees, totalTrainees)));
        return metrics;
    }

    // ── Stipend Admin ──────────────────────────────────────────────────────────
    private List<DashboardMetricDTO> stipendAdminMetrics() {
        List<DashboardMetricDTO> metrics = new ArrayList<>();
        // TODO: wire to StipendDisbursement module — disbursements awaiting approval.
        metrics.add(DashboardMetricDTO.of("pendingStipendApprovals", 0));
        // TODO: wire to StipendDisbursement module — total disbursed this month.
        metrics.add(DashboardMetricDTO.of("totalDisbursedThisMonth", BigDecimal.ZERO));
        // TODO: wire to StipendDisbursement module — count of withheld disbursements.
        metrics.add(DashboardMetricDTO.of("withheldCount", 0));
        // TODO: wire to OJTAttendanceSummary module — attendance compliance rate.
        metrics.add(DashboardMetricDTO.of("attendanceComplianceRate", 0.0));
        return metrics;
    }

    // ── Admin ────────────────────────────────────────────────────────────────
    private List<DashboardMetricDTO> adminMetrics() {
        long totalTrainees = traineeRepository.count();
        long placedTrainees = placementRepository.countDistinctPlacedTrainees();

        List<DashboardMetricDTO> metrics = new ArrayList<>();
        metrics.add(DashboardMetricDTO.of("totalActiveTrainees",
                traineeRepository.countByStatus(Trainee.Status.Active)));
        metrics.add(DashboardMetricDTO.of("totalActiveEmployers",
                employerRepository.countByStatus(Employer.Status.Active)));
        metrics.add(DashboardMetricDTO.of("totalActiveBatches",
                trainingBatchRepository.countByStatus(TrainingBatch.Status.Active)));
        metrics.add(DashboardMetricDTO.of("overallPlacementRate", percentage(placedTrainees, totalTrainees)));
        // TODO: wire to CompetencyResult module — overall competency pass rate.
        metrics.add(DashboardMetricDTO.of("overallCompetencyPassRate", 0.0));
        // TODO: wire to Notification module — undelivered / pending notifications.
        metrics.add(DashboardMetricDTO.of("pendingNotifications", 0));
        return metrics;
    }

    // ── Helpers ────────────────────────────────────────────────────────────────
    private Map<String, Object> progress(int completed, int total) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("completed", completed);
        m.put("total", total);
        return m;
    }

    private Map<String, Object> stipendSummary() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalDisbursed", BigDecimal.ZERO);
        m.put("disbursementCount", 0);
        return m;
    }

    /** Percentage of {@code part} over {@code total}, rounded to 1 decimal (0 when total is 0). */
    private double percentage(long part, long total) {
        if (total == 0) {
            return 0.0;
        }
        return Math.round(part * 1000.0 / total) / 10.0;
    }

    private DashboardResponseDTO copyAsCached(DashboardResponseDTO source) {
        return DashboardResponseDTO.builder()
                .role(source.getRole())
                .generatedAt(source.getGeneratedAt())
                .cached(true)
                .metrics(source.getMetrics())
                .build();
    }

    private static final class CacheEntry {
        private final DashboardResponseDTO response;
        private final long expiresAtMillis;

        private CacheEntry(DashboardResponseDTO response, long expiresAtMillis) {
            this.response = response;
            this.expiresAtMillis = expiresAtMillis;
        }

        private boolean isExpired() {
            return System.currentTimeMillis() >= expiresAtMillis;
        }
    }
}
