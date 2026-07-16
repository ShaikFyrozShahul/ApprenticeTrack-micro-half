package com.cts.springboot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.cts.springboot.dto.AuditLogResponseDTO;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.repository.AuditLogRepository;

@ExtendWith(MockitoExtension.class)
class AuditServiceImplTest {

    @Mock private AuditLogRepository auditLogRepository;
    @InjectMocks private AuditServiceImpl service;

    // ── Capture ────────────────────────────────────────────────────────────────

    @Test
    void record_persistsImmutableEntryWithAllFields() {
        service.record(7L, "StipendApproved", "Stipend", "DisbursementID=99");

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());

        AuditLog saved = captor.getValue();
        assertThat(saved.getUserID()).isEqualTo(7L);
        assertThat(saved.getAction()).isEqualTo("StipendApproved");
        assertThat(saved.getModule()).isEqualTo("Stipend");
        assertThat(saved.getDetails()).isEqualTo("DisbursementID=99");
        assertThat(saved.getTimestamp()).isNotNull();
        // No bound HTTP request in a unit test → IP resolves to null gracefully.
        assertThat(saved.getIpAddress()).isNull();
    }

    // ── Query filters ───────────────────────────────────────────────────────────

    @Test
    void getAuditLogs_passesFiltersAndMapsToDto() {
        LocalDateTime start = LocalDateTime.of(2026, 7, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 7, 15, 23, 59);
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "timestamp"));

        AuditLog entry = AuditLog.builder()
                .userID(7L).action("StipendApproved").module("Stipend")
                .details("DisbursementID=99").ipAddress("10.0.0.1")
                .timestamp(LocalDateTime.of(2026, 7, 10, 12, 0)).build();
        entry.setAuditID(1L);

        when(auditLogRepository.findAllWithFilters(
                eq(7L), eq("Stipend"), eq("Approved"), eq(start), eq(end), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(entry)));

        Page<AuditLogResponseDTO> result =
                service.getAuditLogs(7L, "Stipend", "Approved", start, end, pageable);

        assertThat(result.getContent()).hasSize(1);
        AuditLogResponseDTO dto = result.getContent().get(0);
        assertThat(dto.getAuditID()).isEqualTo(1L);
        assertThat(dto.getUserID()).isEqualTo(7L);
        assertThat(dto.getModule()).isEqualTo("Stipend");
        assertThat(dto.getIpAddress()).isEqualTo("10.0.0.1");
        assertThat(dto.getDetails()).isEqualTo("DisbursementID=99");
    }

    @Test
    void getAuditLogs_withNoFilters_returnsAllViaRepository() {
        Pageable pageable = PageRequest.of(0, 20);
        when(auditLogRepository.findAllWithFilters(
                isNull(), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        Page<AuditLogResponseDTO> result =
                service.getAuditLogs(null, null, null, null, null, pageable);

        assertThat(result.getContent()).isEmpty();
        verify(auditLogRepository).findAllWithFilters(null, null, null, null, null, pageable);
    }
}
