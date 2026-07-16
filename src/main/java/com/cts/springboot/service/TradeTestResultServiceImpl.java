package com.cts.springboot.service;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.BulkPublishResponseDTO;
import com.cts.springboot.dto.CompetencyResultResponseDTO;
import com.cts.springboot.dto.TradeTestResultResponseDTO;
import com.cts.springboot.exception.ResultAlreadyPublishedException;
import com.cts.springboot.exception.TradeTestNotFoundException;
import com.cts.springboot.exception.TradeTestResultNotFoundException;
import com.cts.springboot.exception.UserNotFoundException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.CompetencyResult;
import com.cts.springboot.model.TradeCourse;
import com.cts.springboot.model.TradeTest;
import com.cts.springboot.model.TradeTestResult;
import com.cts.springboot.model.TradeTestResult.OverallOutcome;
import com.cts.springboot.model.TradeTestResult.Status;
import com.cts.springboot.model.Trainee;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.CompetencyResultRepository;
import com.cts.springboot.repository.CourseEnrollmentRepository;
import com.cts.springboot.repository.TradeCourseRepository;
import com.cts.springboot.repository.TradeTestRepository;
import com.cts.springboot.repository.TradeTestResultRepository;
import com.cts.springboot.repository.TraineeRepository;
import com.cts.springboot.repository.UserRepository;

@Service
public class TradeTestResultServiceImpl implements TradeTestResultService {

    private static final String MODULE = "ResultPublish";

    private final TradeTestResultRepository resultRepository;
    private final TradeTestRepository tradeTestRepository;
    private final CompetencyResultRepository competencyResultRepository;
    private final CourseEnrollmentRepository enrollmentRepository;
    private final TraineeRepository traineeRepository;
    private final TradeCourseRepository courseRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final NotificationDispatcher notificationDispatcher;

    public TradeTestResultServiceImpl(TradeTestResultRepository resultRepository,
                                      TradeTestRepository tradeTestRepository,
                                      CompetencyResultRepository competencyResultRepository,
                                      CourseEnrollmentRepository enrollmentRepository,
                                      TraineeRepository traineeRepository,
                                      TradeCourseRepository courseRepository,
                                      UserRepository userRepository,
                                      AuditLogRepository auditLogRepository,
                                      NotificationDispatcher notificationDispatcher) {
        this.resultRepository = resultRepository;
        this.tradeTestRepository = tradeTestRepository;
        this.competencyResultRepository = competencyResultRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.traineeRepository = traineeRepository;
        this.courseRepository = courseRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.notificationDispatcher = notificationDispatcher;
    }

    @Override
    @Transactional
    public List<TradeTestResultResponseDTO> compute(Long testID, String actorEmail) {
        User actor = findUser(actorEmail);
        TradeTest test = findTest(testID);

        List<Long> traineeIDs = enrollmentRepository.findByBatchID(test.getBatchID()).stream()
                .map(e -> e.getTraineeID())
                .distinct()
                .collect(Collectors.toList());

        List<TradeTestResult> computed = traineeIDs.stream()
                .map(traineeID -> computeForTrainee(testID, traineeID))
                .filter(r -> r != null)
                .collect(Collectors.toList());

        auditLogRepository.save(AuditLog.builder()
                .userID(actor.getUserID())
                .action("TradeTestResultsComputed: TestID=" + testID + ", records=" + computed.size())
                .module(MODULE).build());

        return computed.stream().map(this::toResponseDTO).collect(Collectors.toList());
    }

    private TradeTestResult computeForTrainee(Long testID, Long traineeID) {
        List<CompetencyResult> unitResults = competencyResultRepository.findByTestIDAndTraineeID(testID, traineeID);

        OverallOutcome outcome;
        if (unitResults.isEmpty()) {
            outcome = OverallOutcome.Absent;
        } else if (unitResults.stream().allMatch(r -> r.getOutcome() == CompetencyResult.Outcome.Competent)) {
            outcome = OverallOutcome.Pass;
        } else {
            outcome = OverallOutcome.Fail;
        }
        boolean reassessment = outcome == OverallOutcome.Fail;

        TradeTestResult result = resultRepository.findByTestIDAndTraineeID(testID, traineeID).orElse(null);
        if (result != null && result.getStatus() == Status.Published) {
            // Never overwrite an already-published result; return it unchanged.
            return result;
        }
        if (result == null) {
            result = TradeTestResult.builder()
                    .testID(testID)
                    .traineeID(traineeID)
                    .status(Status.Draft)
                    .build();
        }
        result.setOverallOutcome(outcome);
        result.setReassessmentRequired(reassessment);
        return resultRepository.save(result);
    }

    @Override
    @Transactional(readOnly = true)
    public TradeTestResultResponseDTO getById(Long finalResultID) {
        TradeTestResult result = findResult(finalResultID);
        TradeTestResultResponseDTO dto = toResponseDTO(result);

        List<CompetencyResultResponseDTO> breakdown =
                competencyResultRepository.findByTestIDAndTraineeID(result.getTestID(), result.getTraineeID())
                        .stream().map(this::toCompetencyDTO).collect(Collectors.toList());
        dto.setUnitWiseBreakdown(breakdown);
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TradeTestResultResponseDTO> getResults(Long testID, Long traineeID, OverallOutcome overallOutcome,
                                                       Boolean reassessmentRequired, Status status, Pageable pageable) {
        return resultRepository
                .findAllWithFilters(testID, traineeID, overallOutcome, reassessmentRequired, status, pageable)
                .map(this::toResponseDTO);
    }

    @Override
    @Transactional
    public TradeTestResultResponseDTO publish(Long finalResultID, String actorEmail) {
        User actor = findUser(actorEmail);
        TradeTestResult result = findResult(finalResultID);
        doPublish(result, actor);
        return toResponseDTO(result);
    }

    @Override
    @Transactional
    public BulkPublishResponseDTO bulkPublish(List<Long> finalResultIDs, String actorEmail) {
        User actor = findUser(actorEmail);
        BulkPublishResponseDTO response = new BulkPublishResponseDTO();
        response.setTotalRequested(finalResultIDs.size());

        for (Long id : finalResultIDs) {
            try {
                TradeTestResult result = findResult(id);
                doPublish(result, actor);
                response.addPublished(id);
            } catch (RuntimeException ex) {
                response.addFailed(id, ex.getMessage());
            }
        }
        return response;
    }

    private void doPublish(TradeTestResult result, User actor) {
        if (result.getStatus() != Status.Draft) {
            throw new ResultAlreadyPublishedException(
                    "Only results in 'Draft' status can be published. Current status: "
                    + result.getStatus() + ". FinalResultID: " + result.getFinalResultID());
        }

        result.setStatus(Status.Published);
        result.setPublishedDate(LocalDate.now());
        resultRepository.save(result);

        // Declare results on the parent trade test.
        tradeTestRepository.findById(result.getTestID()).ifPresent(test -> {
            test.setStatus(TradeTest.Status.ResultsDeclared);
            tradeTestRepository.save(test);
        });

        auditLogRepository.save(AuditLog.builder()
                .userID(actor.getUserID())
                .action("TradeTestResultPublished: FinalResultID=" + result.getFinalResultID()
                        + ", TestID=" + result.getTestID() + ", TraineeID=" + result.getTraineeID()
                        + ", Outcome=" + result.getOverallOutcome())
                .module(MODULE).build());

        notificationDispatcher.notifyTrainee(result.getTraineeID(),
                "Your trade test result has been published. Outcome: " + result.getOverallOutcome()
                + (Boolean.TRUE.equals(result.getReassessmentRequired()) ? " (reassessment required)." : "."),
                com.cts.springboot.model.Notification.Category.Assessment);
    }

    // ── Lookups & mapping ────────────────────────────────────────────────────
    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found with email: " + email));
    }

    private TradeTest findTest(Long testID) {
        return tradeTestRepository.findById(testID)
                .orElseThrow(() -> new TradeTestNotFoundException("Trade test not found with ID: " + testID));
    }

    private TradeTestResult findResult(Long finalResultID) {
        return resultRepository.findById(finalResultID)
                .orElseThrow(() -> new TradeTestResultNotFoundException(
                        "Trade test result not found with ID: " + finalResultID));
    }

    private TradeTestResultResponseDTO toResponseDTO(TradeTestResult r) {
        Long courseID = tradeTestRepository.findById(r.getTestID())
                .map(TradeTest::getCourseID).orElse(null);
        String courseName = courseID == null ? null
                : courseRepository.findById(courseID).map(TradeCourse::getCourseName).orElse(null);
        String traineeName = traineeRepository.findById(r.getTraineeID())
                .map(Trainee::getName).orElse(null);

        return TradeTestResultResponseDTO.builder()
                .finalResultID(r.getFinalResultID())
                .testID(r.getTestID())
                .traineeID(r.getTraineeID())
                .traineeName(traineeName)
                .courseID(courseID)
                .courseName(courseName)
                .overallOutcome(r.getOverallOutcome())
                .reassessmentRequired(r.getReassessmentRequired())
                .publishedDate(r.getPublishedDate())
                .status(r.getStatus())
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
