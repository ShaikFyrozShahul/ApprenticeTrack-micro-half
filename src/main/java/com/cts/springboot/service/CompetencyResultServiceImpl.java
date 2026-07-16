package com.cts.springboot.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.BulkCompetencyResultResponseDTO;
import com.cts.springboot.dto.CompetencyResultCreateRequestDTO;
import com.cts.springboot.dto.CompetencyResultResponseDTO;
import com.cts.springboot.exception.CompetencyUnitNotFoundException;
import com.cts.springboot.exception.DuplicateCompetencyResultException;
import com.cts.springboot.exception.InvalidMarksException;
import com.cts.springboot.exception.TestNotConductedException;
import com.cts.springboot.exception.TraineeNotEnrolledException;
import com.cts.springboot.exception.TradeTestNotFoundException;
import com.cts.springboot.exception.UnitCourseMismatchException;
import com.cts.springboot.exception.UserNotFoundException;
import com.cts.springboot.model.CompetencyResult;
import com.cts.springboot.model.CompetencyResult.Outcome;
import com.cts.springboot.model.CompetencyUnit;
import com.cts.springboot.model.TradeTest;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.CompetencyResultRepository;
import com.cts.springboot.repository.CompetencyUnitRepository;
import com.cts.springboot.repository.CourseEnrollmentRepository;
import com.cts.springboot.repository.TradeTestRepository;
import com.cts.springboot.repository.UserRepository;

@Service
public class CompetencyResultServiceImpl implements CompetencyResultService {

    private static final String MODULE = "Assessment";

    private final CompetencyResultRepository resultRepository;
    private final TradeTestRepository tradeTestRepository;
    private final CompetencyUnitRepository unitRepository;
    private final CourseEnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    @Value("${assessment.pass-threshold-percent:60}")
    private double passThresholdPercent;

    public CompetencyResultServiceImpl(CompetencyResultRepository resultRepository,
                                       TradeTestRepository tradeTestRepository,
                                       CompetencyUnitRepository unitRepository,
                                       CourseEnrollmentRepository enrollmentRepository,
                                       UserRepository userRepository,
                                       AuditService auditService) {
        this.resultRepository = resultRepository;
        this.tradeTestRepository = tradeTestRepository;
        this.unitRepository = unitRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public CompetencyResultResponseDTO createResult(CompetencyResultCreateRequestDTO dto, String assessorEmail) {
        User assessor = findUser(assessorEmail);
        CompetencyResult saved = doCreate(dto, assessor.getUserID());
        return toResponseDTO(saved);
    }

    @Override
    @Transactional
    public BulkCompetencyResultResponseDTO bulkCreate(List<CompetencyResultCreateRequestDTO> results,
                                                      String assessorEmail) {
        User assessor = findUser(assessorEmail);
        BulkCompetencyResultResponseDTO response = new BulkCompetencyResultResponseDTO();
        response.setTotalRequested(results.size());

        for (int i = 0; i < results.size(); i++) {
            try {
                CompetencyResult saved = doCreate(results.get(i), assessor.getUserID());
                response.addCreated(toResponseDTO(saved));
            } catch (RuntimeException ex) {
                response.addFailed(i, ex.getMessage());
            }
        }
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CompetencyResultResponseDTO> getResults(Long testID, Long traineeID, Long unitID,
                                                        Outcome outcome, Pageable pageable) {
        return resultRepository.findAllWithFilters(testID, traineeID, unitID, outcome, pageable)
                .map(this::toResponseDTO);
    }

    // ── Core ─────────────────────────────────────────────────────────────────
    private CompetencyResult doCreate(CompetencyResultCreateRequestDTO dto, Long assessorUserID) {
        TradeTest test = tradeTestRepository.findById(dto.getTestID())
                .orElseThrow(() -> new TradeTestNotFoundException("Trade test not found with ID: " + dto.getTestID()));
        if (test.getStatus() != TradeTest.Status.Conducted) {
            throw new TestNotConductedException(
                    "Results can only be entered for tests in 'Conducted' status. Current status: "
                    + test.getStatus() + ". TestID: " + dto.getTestID());
        }

        if (!enrollmentRepository.existsByTraineeIDAndBatchID(dto.getTraineeID(), test.getBatchID())) {
            throw new TraineeNotEnrolledException(
                    "Trainee " + dto.getTraineeID() + " is not enrolled in batch " + test.getBatchID()
                    + " linked to the test.");
        }

        CompetencyUnit unit = unitRepository.findById(dto.getUnitID())
                .orElseThrow(() -> new CompetencyUnitNotFoundException(
                        "Competency unit not found with ID: " + dto.getUnitID()));
        if (!unit.getCourseID().equals(test.getCourseID())) {
            throw new UnitCourseMismatchException(
                    "Unit " + dto.getUnitID() + " does not belong to course " + test.getCourseID()
                    + " linked to the test.");
        }

        if (dto.getMarksObtained() > dto.getMaxMarks()) {
            throw new InvalidMarksException(
                    "MarksObtained (" + dto.getMarksObtained() + ") must be between 0 and MaxMarks ("
                    + dto.getMaxMarks() + ") inclusive.");
        }

        if (resultRepository.existsByTestIDAndTraineeIDAndUnitID(
                dto.getTestID(), dto.getTraineeID(), dto.getUnitID())) {
            throw new DuplicateCompetencyResultException(
                    "A result already exists for TestID=" + dto.getTestID()
                    + ", TraineeID=" + dto.getTraineeID() + ", UnitID=" + dto.getUnitID());
        }

        Outcome outcome = computeOutcome(dto.getMarksObtained(), dto.getMaxMarks());

        CompetencyResult result = CompetencyResult.builder()
                .testID(dto.getTestID())
                .traineeID(dto.getTraineeID())
                .unitID(dto.getUnitID())
                .assessmentMethod(dto.getAssessmentMethod())
                .marksObtained(dto.getMarksObtained())
                .maxMarks(dto.getMaxMarks())
                .outcome(outcome)
                .assessedByID(assessorUserID)
                .assessmentDate(LocalDate.now())
                .build();
        CompetencyResult saved = resultRepository.save(result);

        auditService.record(assessorUserID, "CompetencyResultEntered", MODULE,
                "Assessment result submitted. ResultID=" + saved.getResultID()
                + ", TestID=" + saved.getTestID() + ", TraineeID=" + saved.getTraineeID()
                + ", UnitID=" + saved.getUnitID() + ", Outcome=" + saved.getOutcome());

        return saved;
    }

    private Outcome computeOutcome(double marksObtained, double maxMarks) {
        double passMark = maxMarks * passThresholdPercent / 100.0;
        return marksObtained >= passMark ? Outcome.Competent : Outcome.NotYetCompetent;
    }

    // ── Lookups & mapping ────────────────────────────────────────────────────
    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found with email: " + email));
    }

    private CompetencyResultResponseDTO toResponseDTO(CompetencyResult r) {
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
