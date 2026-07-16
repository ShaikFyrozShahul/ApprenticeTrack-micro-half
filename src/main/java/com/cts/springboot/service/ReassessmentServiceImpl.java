package com.cts.springboot.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.CompetencyResultResponseDTO;
import com.cts.springboot.dto.ReassessmentAttemptDTO;
import com.cts.springboot.dto.ReassessmentCandidateDTO;
import com.cts.springboot.dto.ReassessmentHistoryDTO;
import com.cts.springboot.dto.ReassessmentResponseDTO;
import com.cts.springboot.dto.ReassessmentScheduleRequestDTO;
import com.cts.springboot.exception.InvalidReassessmentDateException;
import com.cts.springboot.exception.MaxReassessmentAttemptsException;
import com.cts.springboot.exception.ReassessmentNotEligibleException;
import com.cts.springboot.exception.ReassessmentNotFoundException;
import com.cts.springboot.exception.TradeTestNotFoundException;
import com.cts.springboot.exception.UserNotFoundException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.CompetencyResult;
import com.cts.springboot.model.CourseEnrollment;
import com.cts.springboot.model.Notification;
import com.cts.springboot.model.Reassessment;
import com.cts.springboot.model.TradeTest;
import com.cts.springboot.model.TradeTestResult;
import com.cts.springboot.model.TradeTestResult.OverallOutcome;
import com.cts.springboot.model.Trainee;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.CompetencyResultRepository;
import com.cts.springboot.repository.CourseEnrollmentRepository;
import com.cts.springboot.repository.ReassessmentRepository;
import com.cts.springboot.repository.TradeTestRepository;
import com.cts.springboot.repository.TradeTestResultRepository;
import com.cts.springboot.repository.TraineeRepository;
import com.cts.springboot.repository.UserRepository;

@Service
public class ReassessmentServiceImpl implements ReassessmentService {

    private static final String MODULE = "Assessment";
    private static final int MAX_ATTEMPTS = 3;
    private static final int COOLING_PERIOD_DAYS = 7;

    private final ReassessmentRepository reassessmentRepository;
    private final TradeTestRepository tradeTestRepository;
    private final TradeTestResultRepository resultRepository;
    private final CompetencyResultRepository competencyResultRepository;
    private final CourseEnrollmentRepository enrollmentRepository;
    private final TraineeRepository traineeRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final NotificationDispatcher notificationDispatcher;

    public ReassessmentServiceImpl(ReassessmentRepository reassessmentRepository,
                                   TradeTestRepository tradeTestRepository,
                                   TradeTestResultRepository resultRepository,
                                   CompetencyResultRepository competencyResultRepository,
                                   CourseEnrollmentRepository enrollmentRepository,
                                   TraineeRepository traineeRepository,
                                   UserRepository userRepository,
                                   AuditLogRepository auditLogRepository,
                                   NotificationDispatcher notificationDispatcher) {
        this.reassessmentRepository = reassessmentRepository;
        this.tradeTestRepository = tradeTestRepository;
        this.resultRepository = resultRepository;
        this.competencyResultRepository = competencyResultRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.traineeRepository = traineeRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.notificationDispatcher = notificationDispatcher;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReassessmentCandidateDTO> getCandidates(Long courseID, Long batchID) {
        List<ReassessmentCandidateDTO> candidates = new ArrayList<>();
        for (TradeTestResult result : resultRepository.findByReassessmentRequiredTrue()) {
            TradeTest test = tradeTestRepository.findById(result.getTestID()).orElse(null);
            if (test == null) {
                continue;
            }
            if (courseID != null && !courseID.equals(test.getCourseID())) {
                continue;
            }
            if (batchID != null && !batchID.equals(test.getBatchID())) {
                continue;
            }
            Long originalTestID = test.getParentTestID() != null ? test.getParentTestID() : test.getTestID();
            long count = reassessmentRepository
                    .countByTraineeIDAndOriginalTestID(result.getTraineeID(), originalTestID);
            candidates.add(ReassessmentCandidateDTO.builder()
                    .traineeID(result.getTraineeID())
                    .traineeName(resolveTraineeName(result.getTraineeID()))
                    .originalTestID(originalTestID)
                    .courseID(test.getCourseID())
                    .batchID(test.getBatchID())
                    .originalTestDate(resolveTestDate(originalTestID))
                    .overallOutcome(result.getOverallOutcome())
                    .reassessmentCount(count)
                    .build());
        }
        return candidates;
    }

    @Override
    @Transactional
    public ReassessmentResponseDTO schedule(ReassessmentScheduleRequestDTO dto, String actorEmail) {
        User actor = findUser(actorEmail);
        TradeTest originalTest = findTest(dto.getOriginalTestID());

        // Eligibility: a Fail result flagged for reassessment must exist for the trainee.
        TradeTestResult result = resultRepository
                .findByTestIDAndTraineeID(dto.getOriginalTestID(), dto.getTraineeID())
                .orElseThrow(() -> new ReassessmentNotEligibleException(
                        "Trainee " + dto.getTraineeID() + " has no result for test " + dto.getOriginalTestID()
                        + " and is not eligible for reassessment."));
        if (result.getOverallOutcome() != OverallOutcome.Fail
                || !Boolean.TRUE.equals(result.getReassessmentRequired())) {
            throw new ReassessmentNotEligibleException(
                    "Trainee " + dto.getTraineeID() + " is not eligible for reassessment on test "
                    + dto.getOriginalTestID() + " (outcome=" + result.getOverallOutcome()
                    + ", reassessmentRequired=" + result.getReassessmentRequired() + ").");
        }

        // Cooling period: new date must be >= 7 days after the original test date.
        LocalDate earliest = originalTest.getTestDate().plusDays(COOLING_PERIOD_DAYS);
        if (dto.getNewTestDate().isBefore(earliest)) {
            throw new InvalidReassessmentDateException(
                    "New test date must be at least " + COOLING_PERIOD_DAYS
                    + " days after the original test date (" + originalTest.getTestDate()
                    + "). Earliest allowed: " + earliest + ".");
        }

        // Maximum 3 attempts per trainee per trade test.
        long attempts = reassessmentRepository
                .countByTraineeIDAndOriginalTestID(dto.getTraineeID(), dto.getOriginalTestID());
        if (attempts >= MAX_ATTEMPTS) {
            throw new MaxReassessmentAttemptsException("Maximum reassessment attempts exceeded");
        }

        // Create the new trade test linked to the original via parentTestID.
        TradeTest newTest = tradeTestRepository.save(TradeTest.builder()
                .courseID(originalTest.getCourseID())
                .batchID(originalTest.getBatchID())
                .assessorID(dto.getAssessorID())
                .testDate(dto.getNewTestDate())
                .venueID(dto.getVenueID())
                .parentTestID(dto.getOriginalTestID())
                .status(TradeTest.Status.Scheduled)
                .build());

        Reassessment reassessment = reassessmentRepository.save(Reassessment.builder()
                .traineeID(dto.getTraineeID())
                .originalTestID(dto.getOriginalTestID())
                .newTestID(newTest.getTestID())
                .assessorID(dto.getAssessorID())
                .venueID(dto.getVenueID())
                .scheduledDate(dto.getNewTestDate())
                .attemptNumber((int) attempts + 1)
                .build());

        audit(actor.getUserID(), "ReassessmentScheduled: TraineeID=" + dto.getTraineeID()
                + ", OriginalTestID=" + dto.getOriginalTestID() + ", NewTestID=" + newTest.getTestID()
                + ", Attempt=" + reassessment.getAttemptNumber());

        notificationDispatcher.notifyTrainee(dto.getTraineeID(),
                "A reassessment (attempt " + reassessment.getAttemptNumber() + ") has been scheduled for "
                + dto.getNewTestDate() + ".", Notification.Category.Assessment);
        notificationDispatcher.notifyUser(dto.getAssessorID(),
                "You have been assigned to reassessment test #" + newTest.getTestID()
                + " on " + dto.getNewTestDate() + ".", Notification.Category.Assessment);

        return toResponseDTO(reassessment);
    }

    @Override
    @Transactional(readOnly = true)
    public ReassessmentHistoryDTO getHistory(Long reassessmentID) {
        Reassessment reassessment = findReassessment(reassessmentID);
        Long traineeID = reassessment.getTraineeID();
        Long originalTestID = reassessment.getOriginalTestID();

        List<ReassessmentAttemptDTO> attempts = new ArrayList<>();
        // Attempt 0 = the original test.
        attempts.add(buildAttempt(0, originalTestID, traineeID));
        // Subsequent reassessment attempts in order.
        for (Reassessment r : reassessmentRepository
                .findByTraineeIDAndOriginalTestIDOrderByAttemptNumberAsc(traineeID, originalTestID)) {
            attempts.add(buildAttempt(r.getAttemptNumber(), r.getNewTestID(), traineeID));
        }

        long total = reassessmentRepository.countByTraineeIDAndOriginalTestID(traineeID, originalTestID);
        return ReassessmentHistoryDTO.builder()
                .traineeID(traineeID)
                .traineeName(resolveTraineeName(traineeID))
                .originalTestID(originalTestID)
                .totalAttempts(total)
                .attempts(attempts)
                .build();
    }

    @Override
    @Transactional
    public ReassessmentResponseDTO recalculate(Long reassessmentID, String actorEmail) {
        User actor = findUser(actorEmail);
        Reassessment reassessment = findReassessment(reassessmentID);
        TradeTest newTest = findTest(reassessment.getNewTestID());
        Long traineeID = reassessment.getTraineeID();

        OverallOutcome outcome = computeOutcome(reassessment.getNewTestID(), traineeID);

        // Upsert the reassessment test's result.
        TradeTestResult newResult = resultRepository
                .findByTestIDAndTraineeID(reassessment.getNewTestID(), traineeID)
                .orElseGet(() -> TradeTestResult.builder()
                        .testID(reassessment.getNewTestID())
                        .traineeID(traineeID)
                        .status(TradeTestResult.Status.Draft)
                        .build());
        newResult.setOverallOutcome(outcome);
        newResult.setReassessmentRequired(outcome == OverallOutcome.Fail);
        resultRepository.save(newResult);

        reassessment.setOutcome(outcome);
        reassessmentRepository.save(reassessment);

        if (outcome == OverallOutcome.Pass) {
            // Clear reassessment flag on the original result so the trainee drops off the list.
            resultRepository.findByTestIDAndTraineeID(reassessment.getOriginalTestID(), traineeID)
                    .ifPresent(original -> {
                        original.setReassessmentRequired(false);
                        resultRepository.save(original);
                    });
            completeEnrollmentIfEligible(traineeID, newTest.getCourseID());
        }

        audit(actor.getUserID(), "ReassessmentRecalculated: ReassessmentID=" + reassessmentID
                + ", NewTestID=" + reassessment.getNewTestID() + ", Outcome=" + outcome);

        notificationDispatcher.notifyTrainee(traineeID,
                "Your reassessment result has been recorded. Outcome: " + outcome + ".",
                Notification.Category.Assessment);

        return toResponseDTO(reassessment);
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private OverallOutcome computeOutcome(Long testID, Long traineeID) {
        List<CompetencyResult> unitResults =
                competencyResultRepository.findByTestIDAndTraineeID(testID, traineeID);
        if (unitResults.isEmpty()) {
            return OverallOutcome.Absent;
        }
        boolean allCompetent = unitResults.stream()
                .allMatch(r -> r.getOutcome() == CompetencyResult.Outcome.Competent);
        return allCompetent ? OverallOutcome.Pass : OverallOutcome.Fail;
    }

    private void completeEnrollmentIfEligible(Long traineeID, Long courseID) {
        List<CourseEnrollment> enrollments =
                enrollmentRepository.findByTraineeIDAndCourseID(traineeID, courseID);
        for (CourseEnrollment enrollment : enrollments) {
            if (enrollment.getStatus() != CourseEnrollment.Status.Withdrawn) {
                enrollment.setStatus(CourseEnrollment.Status.Completed);
                enrollmentRepository.save(enrollment);
            }
        }
    }

    private ReassessmentAttemptDTO buildAttempt(int attemptNumber, Long testID, Long traineeID) {
        LocalDate testDate = resolveTestDate(testID);
        OverallOutcome outcome = resultRepository.findByTestIDAndTraineeID(testID, traineeID)
                .map(TradeTestResult::getOverallOutcome).orElse(null);
        List<CompetencyResultResponseDTO> scores =
                competencyResultRepository.findByTestIDAndTraineeID(testID, traineeID).stream()
                        .map(this::toCompetencyDTO).collect(Collectors.toList());
        return ReassessmentAttemptDTO.builder()
                .attemptNumber(attemptNumber)
                .testID(testID)
                .testDate(testDate)
                .outcome(outcome)
                .unitScores(scores)
                .build();
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found with email: " + email));
    }

    private TradeTest findTest(Long testID) {
        return tradeTestRepository.findById(testID)
                .orElseThrow(() -> new TradeTestNotFoundException("Trade test not found with ID: " + testID));
    }

    private Reassessment findReassessment(Long id) {
        return reassessmentRepository.findById(id)
                .orElseThrow(() -> new ReassessmentNotFoundException("Reassessment not found with ID: " + id));
    }

    private String resolveTraineeName(Long traineeID) {
        return traineeRepository.findById(traineeID).map(Trainee::getName).orElse(null);
    }

    private LocalDate resolveTestDate(Long testID) {
        return tradeTestRepository.findById(testID).map(TradeTest::getTestDate).orElse(null);
    }

    private void audit(Long userID, String action) {
        auditLogRepository.save(AuditLog.builder()
                .userID(userID).action(action).module(MODULE).build());
    }

    private ReassessmentResponseDTO toResponseDTO(Reassessment r) {
        return ReassessmentResponseDTO.builder()
                .reassessmentID(r.getReassessmentID())
                .traineeID(r.getTraineeID())
                .originalTestID(r.getOriginalTestID())
                .newTestID(r.getNewTestID())
                .assessorID(r.getAssessorID())
                .venueID(r.getVenueID())
                .scheduledDate(r.getScheduledDate())
                .attemptNumber(r.getAttemptNumber())
                .outcome(r.getOutcome())
                .build();
    }

    private CompetencyResultResponseDTO toCompetencyDTO(CompetencyResult r) {
        return CompetencyResultResponseDTO.builder()
                .resultID(r.getResultID())
                .testID(r.getTestID())
                .traineeID(r.getTraineeID())
                .unitID(r.getUnitID())
                .assessmentMethod(r.getAssessmentMethod())
                .marksObtained(r.getMarksObtained())
                .maxMarks(r.getMaxMarks())
                .outcome(r.getOutcome())
                .assessedByID(r.getAssessedByID())
                .assessmentDate(r.getAssessmentDate())
                .build();
    }
}
