package com.cts.springboot.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.cts.springboot.model.StipendDisbursement;
import com.cts.springboot.model.StipendDisbursement.Status;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.ApprenticeshipVacancyRepository;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.OJTAttendanceSummaryRepository;
import com.cts.springboot.repository.PlacementRepository;
import com.cts.springboot.repository.StipendDisbursementRepository;
import com.cts.springboot.repository.UserRepository;

/**
 * Verifies the stipend-approval trigger auto-captures an audit entry via {@link AuditService}.
 */
@ExtendWith(MockitoExtension.class)
class StipendAuditTriggerTest {

    @Mock private StipendDisbursementRepository stipendRepository;
    @Mock private PlacementRepository placementRepository;
    @Mock private ApprenticeshipVacancyRepository vacancyRepository;
    @Mock private OJTAttendanceSummaryRepository attendanceRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuditLogRepository auditLogRepository;
    @Mock private AuditService auditService;
    @Mock private NotificationDispatcher notificationDispatcher;

    @InjectMocks private StipendServiceImpl service;

    @Test
    void approve_capturesStipendApprovedAuditEntry() {
        User admin = User.builder().userID(3L).email("admin@ex.com").name("Admin").build();
        StipendDisbursement pending = StipendDisbursement.builder()
                .traineeID(20L).placementID(5L).month(7).year(2026)
                .attendancePercent(95.0).stipendAmount(new BigDecimal("5000.00"))
                .status(Status.Pending).build();
        pending.setDisbursementID(99L);

        when(userRepository.findByEmail("admin@ex.com")).thenReturn(Optional.of(admin));
        when(stipendRepository.findById(99L)).thenReturn(Optional.of(pending));

        service.approve(99L, "admin@ex.com");

        verify(auditService).record(eq(3L), eq("StipendApproved"), eq("Stipend"), any(String.class));
        verify(stipendRepository).save(pending);
    }
}
