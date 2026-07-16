package com.cts.springboot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.cts.springboot.dto.ReassessmentResponseDTO;
import com.cts.springboot.dto.ReassessmentScheduleRequestDTO;
import com.cts.springboot.exception.InvalidReassessmentDateException;
import com.cts.springboot.exception.MaxReassessmentAttemptsException;
import com.cts.springboot.exception.ReassessmentNotEligibleException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.Reassessment;
import com.cts.springboot.model.TradeTest;
import com.cts.springboot.model.TradeTestResult;
import com.cts.springboot.model.TradeTestResult.OverallOutcome;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.CompetencyResultRepository;
import com.cts.springboot.repository.CourseEnrollmentRepository;
import com.cts.springboot.repository.ReassessmentRepository;
import com.cts.springboot.repository.TradeTestRepository;
import com.cts.springboot.repository.TradeTestResultRepository;
import com.cts.springboot.repository.TraineeRepository;
import com.cts.springboot.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class ReassessmentServiceImplTest {

    @Mock private ReassessmentRepository reassessmentRepository;
    @Mock private TradeTestRepository tradeTestRepository;
    @Mock private TradeTestResultRepository resultRepository;
    @Mock private CompetencyResultRepository competencyResultRepository;
    @Mock private CourseEnrollmentRepository enrollmentRepository;
    @Mock private TraineeRepository traineeRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuditLogRepository auditLogRepository;
    @Mock private NotificationDispatcher notificationDispatcher;

    @InjectMocks private ReassessmentServiceImpl service;

    private static final LocalDate ORIGINAL_DATE = LocalDate.of(2026, 7, 1);

    private ReassessmentScheduleRequestDTO request(LocalDate newDate) {
        ReassessmentScheduleRequestDTO dto = new ReassessmentScheduleRequestDTO();
        dto.setTraineeID(20L);
        dto.setOriginalTestID(10L);
        dto.setNewTestDate(newDate);
        dto.setAssessorID(7L);
        dto.setVenueID(3L);
        return dto;
    }

    private void stubActor() {
        lenient().when(userRepository.findByEmail("asr@ex.com"))
                .thenReturn(Optional.of(User.builder().userID(7L).email("asr@ex.com").build()));
    }

    private TradeTest originalTest() {
        return TradeTest.builder().testID(10L).courseID(1L).batchID(2L)
                .assessorID(7L).testDate(ORIGINAL_DATE).venueID(3L)
                .status(TradeTest.Status.ResultsDeclared).build();
    }

    private TradeTestResult failResult() {
        return TradeTestResult.builder().finalResultID(100L).testID(10L).traineeID(20L)
                .overallOutcome(OverallOutcome.Fail).reassessmentRequired(true)
                .status(TradeTestResult.Status.Published).build();
    }

    @Test
    void schedule_success_createsLinkedTestAndRecord() {
        stubActor();
        when(tradeTestRepository.findById(10L)).thenReturn(Optional.of(originalTest()));
        when(resultRepository.findByTestIDAndTraineeID(10L, 20L)).thenReturn(Optional.of(failResult()));
        when(reassessmentRepository.countByTraineeIDAndOriginalTestID(20L, 10L)).thenReturn(0L);
        when(tradeTestRepository.save(any(TradeTest.class))).thenAnswer(inv -> {
            TradeTest t = inv.getArgument(0);
            t.setTestID(11L);
            return t;
        });
        when(reassessmentRepository.save(any(Reassessment.class))).thenAnswer(inv -> {
            Reassessment r = inv.getArgument(0);
            r.setReassessmentID(50L);
            return r;
        });

        ReassessmentResponseDTO result = service.schedule(request(ORIGINAL_DATE.plusDays(8)), "asr@ex.com");

        assertThat(result.getReassessmentID()).isEqualTo(50L);
        assertThat(result.getNewTestID()).isEqualTo(11L);
        assertThat(result.getAttemptNumber()).isEqualTo(1);
        // New test must link back to the original via parentTestID.
        verify(tradeTestRepository).save(org.mockito.ArgumentMatchers.argThat(
                t -> t != null && Long.valueOf(10L).equals(t.getParentTestID())));
        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    void schedule_notEligible_whenResultNotFail() {
        stubActor();
        TradeTestResult passResult = failResult();
        passResult.setOverallOutcome(OverallOutcome.Pass);
        passResult.setReassessmentRequired(false);
        when(tradeTestRepository.findById(10L)).thenReturn(Optional.of(originalTest()));
        when(resultRepository.findByTestIDAndTraineeID(10L, 20L)).thenReturn(Optional.of(passResult));

        assertThatThrownBy(() -> service.schedule(request(ORIGINAL_DATE.plusDays(8)), "asr@ex.com"))
                .isInstanceOf(ReassessmentNotEligibleException.class);
        verify(reassessmentRepository, never()).save(any());
    }

    @Test
    void schedule_coolingPeriodViolation_throws() {
        stubActor();
        when(tradeTestRepository.findById(10L)).thenReturn(Optional.of(originalTest()));
        when(resultRepository.findByTestIDAndTraineeID(10L, 20L)).thenReturn(Optional.of(failResult()));

        // 6 days < 7-day cooling period
        assertThatThrownBy(() -> service.schedule(request(ORIGINAL_DATE.plusDays(6)), "asr@ex.com"))
                .isInstanceOf(InvalidReassessmentDateException.class);
        verify(tradeTestRepository, never()).save(any());
    }

    @Test
    void schedule_fourthAttempt_throwsMaxExceeded() {
        stubActor();
        when(tradeTestRepository.findById(10L)).thenReturn(Optional.of(originalTest()));
        when(resultRepository.findByTestIDAndTraineeID(10L, 20L)).thenReturn(Optional.of(failResult()));
        when(reassessmentRepository.countByTraineeIDAndOriginalTestID(20L, 10L)).thenReturn(3L);

        assertThatThrownBy(() -> service.schedule(request(ORIGINAL_DATE.plusDays(30)), "asr@ex.com"))
                .isInstanceOf(MaxReassessmentAttemptsException.class)
                .hasMessage("Maximum reassessment attempts exceeded");
    }

    @Test
    void recalculate_pass_completesEnrollmentAndClearsOriginalFlag() {
        stubActor();
        Reassessment reassessment = Reassessment.builder()
                .reassessmentID(50L).traineeID(20L).originalTestID(10L).newTestID(11L)
                .assessorID(7L).venueID(3L).scheduledDate(ORIGINAL_DATE.plusDays(8)).attemptNumber(1).build();
        when(reassessmentRepository.findById(50L)).thenReturn(Optional.of(reassessment));
        when(tradeTestRepository.findById(11L)).thenReturn(Optional.of(
                TradeTest.builder().testID(11L).courseID(1L).batchID(2L).assessorID(7L)
                        .testDate(ORIGINAL_DATE.plusDays(8)).venueID(3L)
                        .status(TradeTest.Status.Conducted).parentTestID(10L).build()));
        // All unit results competent → Pass
        when(competencyResultRepository.findByTestIDAndTraineeID(11L, 20L)).thenReturn(java.util.List.of(
                com.cts.springboot.model.CompetencyResult.builder().resultID(1L).testID(11L).traineeID(20L)
                        .unitID(1L).assessmentMethod(com.cts.springboot.model.CompetencyResult.AssessmentMethod.Practical)
                        .marksObtained(90.0).maxMarks(100.0)
                        .outcome(com.cts.springboot.model.CompetencyResult.Outcome.Competent)
                        .assessedByID(7L).assessmentDate(ORIGINAL_DATE.plusDays(8)).build()));
        when(resultRepository.findByTestIDAndTraineeID(11L, 20L)).thenReturn(Optional.empty());
        when(resultRepository.findByTestIDAndTraineeID(10L, 20L)).thenReturn(Optional.of(failResult()));
        when(enrollmentRepository.findByTraineeIDAndCourseID(20L, 1L)).thenReturn(java.util.List.of(
                com.cts.springboot.model.CourseEnrollment.builder().enrollmentID(1L).traineeID(20L)
                        .courseID(1L).batchID(2L)
                        .status(com.cts.springboot.model.CourseEnrollment.Status.AssessmentPending).build()));

        ReassessmentResponseDTO result = service.recalculate(50L, "asr@ex.com");

        assertThat(result.getOutcome()).isEqualTo(OverallOutcome.Pass);
        // Enrollment transitioned to Completed
        verify(enrollmentRepository).save(org.mockito.ArgumentMatchers.argThat(
                e -> e.getStatus() == com.cts.springboot.model.CourseEnrollment.Status.Completed));
    }
}
