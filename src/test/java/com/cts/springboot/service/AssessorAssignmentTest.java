package com.cts.springboot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.cts.springboot.dto.AssessorAvailabilityDTO;
import com.cts.springboot.dto.TradeTestResponseDTO;
import com.cts.springboot.exception.AssessorScheduleConflictException;
import com.cts.springboot.exception.CourseNotFoundException;
import com.cts.springboot.exception.InvalidAssessorException;
import com.cts.springboot.exception.TradeTestNotEditableException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.TradeTest;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.TradeCourseRepository;
import com.cts.springboot.repository.TradeTestRepository;
import com.cts.springboot.repository.TrainingBatchRepository;
import com.cts.springboot.repository.UserRepository;

/**
 * Covers assessor-assignment validation + conflict detection (TradeTestServiceImpl.assignAssessor)
 * and available-assessor listing (AssessorServiceImpl).
 */
@ExtendWith(MockitoExtension.class)
class AssessorAssignmentTest {

    @Mock private TradeTestRepository tradeTestRepository;
    @Mock private TradeCourseRepository courseRepository;
    @Mock private TrainingBatchRepository batchRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuditLogRepository auditLogRepository;
    @Mock private NotificationDispatcher notificationDispatcher;

    @InjectMocks private TradeTestServiceImpl tradeTestService;
    @InjectMocks private AssessorServiceImpl assessorService;

    private TradeTest scheduledTest(Long id, Long assessorID, LocalDate date) {
        return TradeTest.builder().testID(id).courseID(1L).batchID(1L)
                .assessorID(assessorID).testDate(date).venueID(1L)
                .status(TradeTest.Status.Scheduled).build();
    }

    private User assessor(Long id, User.Status status) {
        return User.builder().userID(id).name("Asr" + id).email("asr" + id + "@ex.com")
                .role(User.Role.Assessor).status(status).build();
    }

    // ── assignAssessor ────────────────────────────────────────────────────────

    @Test
    void assignAssessor_success_reassignsAndNotifies() {
        TradeTest test = scheduledTest(10L, 5L, LocalDate.of(2026, 8, 1));
        when(tradeTestRepository.findById(10L)).thenReturn(Optional.of(test));
        when(userRepository.findById(7L)).thenReturn(Optional.of(assessor(7L, User.Status.Active)));
        when(tradeTestRepository.countScheduleConflicts(eq(7L), eq(test.getTestDate()),
                eq(TradeTest.Status.Cancelled), eq(10L))).thenReturn(0L);
        when(tradeTestRepository.save(any(TradeTest.class))).thenAnswer(inv -> inv.getArgument(0));

        TradeTestResponseDTO result = tradeTestService.assignAssessor(10L, 7L);

        assertThat(result.getAssessorID()).isEqualTo(7L);
        verify(auditLogRepository).save(any(AuditLog.class));
        verify(notificationDispatcher).notifyUser(eq(7L), any(), any());
    }

    @Test
    void assignAssessor_inactiveAssessor_throws() {
        TradeTest test = scheduledTest(10L, 5L, LocalDate.of(2026, 8, 1));
        when(tradeTestRepository.findById(10L)).thenReturn(Optional.of(test));
        when(userRepository.findById(7L)).thenReturn(Optional.of(assessor(7L, User.Status.Inactive)));

        assertThatThrownBy(() -> tradeTestService.assignAssessor(10L, 7L))
                .isInstanceOf(InvalidAssessorException.class);
        verify(tradeTestRepository, never()).save(any());
    }

    @Test
    void assignAssessor_nonAssessorRole_throws() {
        TradeTest test = scheduledTest(10L, 5L, LocalDate.of(2026, 8, 1));
        User trainee = User.builder().userID(7L).name("T").role(User.Role.Trainee)
                .status(User.Status.Active).build();
        when(tradeTestRepository.findById(10L)).thenReturn(Optional.of(test));
        when(userRepository.findById(7L)).thenReturn(Optional.of(trainee));

        assertThatThrownBy(() -> tradeTestService.assignAssessor(10L, 7L))
                .isInstanceOf(InvalidAssessorException.class);
    }

    @Test
    void assignAssessor_scheduleConflict_throwsConflict() {
        TradeTest test = scheduledTest(10L, 5L, LocalDate.of(2026, 8, 1));
        when(tradeTestRepository.findById(10L)).thenReturn(Optional.of(test));
        when(userRepository.findById(7L)).thenReturn(Optional.of(assessor(7L, User.Status.Active)));
        when(tradeTestRepository.countScheduleConflicts(eq(7L), eq(test.getTestDate()),
                eq(TradeTest.Status.Cancelled), eq(10L))).thenReturn(1L);

        assertThatThrownBy(() -> tradeTestService.assignAssessor(10L, 7L))
                .isInstanceOf(AssessorScheduleConflictException.class);
        verify(tradeTestRepository, never()).save(any());
    }

    @Test
    void assignAssessor_testNotScheduled_throwsNotEditable() {
        TradeTest conducted = scheduledTest(10L, 5L, LocalDate.of(2026, 8, 1));
        conducted.setStatus(TradeTest.Status.Conducted);
        when(tradeTestRepository.findById(10L)).thenReturn(Optional.of(conducted));

        assertThatThrownBy(() -> tradeTestService.assignAssessor(10L, 7L))
                .isInstanceOf(TradeTestNotEditableException.class);
    }

    // ── available assessors ───────────────────────────────────────────────────

    @Test
    void getAvailableAssessors_returnsActiveAssessorsWithWorkload() {
        when(courseRepository.existsById(1L)).thenReturn(true);
        when(userRepository.findByRoleAndStatus(User.Role.Assessor, User.Status.Active))
                .thenReturn(List.of(assessor(7L, User.Status.Active)));
        lenient().when(tradeTestRepository.countByAssessorIDAndStatus(7L, TradeTest.Status.Scheduled))
                .thenReturn(3L);

        List<AssessorAvailabilityDTO> result = assessorService.getAvailableAssessors(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getAssessorID()).isEqualTo(7L);
        assertThat(result.get(0).getScheduledTestCount()).isEqualTo(3L);
    }

    @Test
    void getAvailableAssessors_courseNotFound_throws() {
        when(courseRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> assessorService.getAvailableAssessors(99L))
                .isInstanceOf(CourseNotFoundException.class);
    }
}
