package com.cts.assessment.service;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.assessment.client.PlatformClient;
import com.cts.assessment.client.TrainingClient;
import com.cts.assessment.client.dto.AuditLogRequest;
import com.cts.assessment.client.dto.NotificationRequest;
import com.cts.assessment.client.dto.TradeCourseContract;
import com.cts.assessment.client.dto.TraineeContract;
import com.cts.assessment.dto.BulkPublishResponseDTO;
import com.cts.assessment.dto.CompetencyResultResponseDTO;
import com.cts.assessment.dto.TradeTestResultResponseDTO;
import com.cts.assessment.entity.CompetencyResult;
import com.cts.assessment.entity.TradeTest;
import com.cts.assessment.entity.TradeTestResult;
import com.cts.assessment.entity.TradeTestResult.OverallOutcome;
import com.cts.assessment.entity.TradeTestResult.Status;
import com.cts.assessment.exception.ResultAlreadyPublishedException;
import com.cts.assessment.exception.TradeTestNotFoundException;
import com.cts.assessment.exception.TradeTestResultNotFoundException;
import com.cts.assessment.repository.CompetencyResultRepository;
import com.cts.assessment.repository.TradeTestRepository;
import com.cts.assessment.repository.TradeTestResultRepository;

@Service
public class TradeTestResultServiceImpl implements TradeTestResultService {

    private static final String MODULE = "ResultPublish";
    private static final String CATEGORY_ASSESSMENT = "Assessment";

    private final TradeTestResultRepository resultRepository;
    private final TradeTestRepository tradeTestRepository;
    private final CompetencyResultRepository competencyResultRepository;
    private final TrainingClient trainingClient;
    private final PlatformClient platformClient;

    public TradeTestResultServiceImpl(TradeTestResultRepository resultRepository,
                                      TradeTestRepository tradeTestRepository,
                                      CompetencyResultRepository competencyResultRepository,
                                      TrainingClient trainingClient,
                                      PlatformClient platformClient) {
        this.resultRepository = resultRepository;
        this.tradeTestRepository = tradeTestRepository;
        this.competencyResultRepository = competencyResultRepository;
        this.trainingClient = trainingClient;
        this.platformClient = platformClient;
    }

    @Override
    @Transactional
    public List<TradeTestResultResponseDTO> compute(Long testID, Long actorUserID) {
        TradeTest test = findTest(testID);

        // Enrolled trainees for the test's batch come from training-service.
        List<Long> traineeIDs = trainingClient.getEnrolledTraineeIds(test.getBatchID()).stream()
                .distinct()
                .collect(Collectors.toList());

        List<TradeTestResult> computed = traineeIDs.stream()
                .map(traineeID -> computeForTrainee(testID, traineeID))
                .filter(r -> r != null)
                .collect(Collectors.toList());

        platformClient.recordAudit(new AuditLogRequest(actorUserID,
                "TradeTestResultsComputed: TestID=" + testID + ", records=" + computed.size(),
                MODULE, null));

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
    public TradeTestResultResponseDTO publish(Long finalResultID, Long actorUserID) {
        TradeTestResult result = findResult(finalResultID);
        doPublish(result, actorUserID);
        return toResponseDTO(result);
    }

    @Override
    @Transactional
    public BulkPublishResponseDTO bulkPublish(List<Long> finalResultIDs, Long actorUserID) {
        BulkPublishResponseDTO response = new BulkPublishResponseDTO();
        response.setTotalRequested(finalResultIDs.size());

        for (Long id : finalResultIDs) {
            try {
                TradeTestResult result = findResult(id);
                doPublish(result, actorUserID);
                response.addPublished(id);
            } catch (RuntimeException ex) {
                response.addFailed(id, ex.getMessage());
            }
        }
        return response;
    }

    private void doPublish(TradeTestResult result, Long actorUserID) {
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

        platformClient.recordAudit(new AuditLogRequest(actorUserID,
                "TradeTestResultPublished: FinalResultID=" + result.getFinalResultID()
                        + ", TestID=" + result.getTestID() + ", TraineeID=" + result.getTraineeID()
                        + ", Outcome=" + result.getOverallOutcome(),
                MODULE, null));

        platformClient.notify(new NotificationRequest("TRAINEE", result.getTraineeID(),
                "Your trade test result has been published. Outcome: " + result.getOverallOutcome()
                + (Boolean.TRUE.equals(result.getReassessmentRequired()) ? " (reassessment required)." : "."),
                CATEGORY_ASSESSMENT));
    }

    // ── Lookups & mapping ────────────────────────────────────────────────────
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
        String courseName = null;
        if (courseID != null) {
            TradeCourseContract course = trainingClient.getCourse(courseID);
            courseName = course == null ? null : course.getCourseName();
        }
        TraineeContract trainee = trainingClient.getTrainee(r.getTraineeID());
        String traineeName = trainee == null ? null : trainee.getName();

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