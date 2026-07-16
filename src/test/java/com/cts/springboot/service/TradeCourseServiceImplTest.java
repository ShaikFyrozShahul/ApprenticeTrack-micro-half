package com.cts.springboot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.cts.springboot.dto.TradeCourseCreateRequestDTO;
import com.cts.springboot.dto.TradeCourseResponseDTO;
import com.cts.springboot.exception.CourseHasEnrollmentsException;
import com.cts.springboot.exception.CourseNotFoundException;
import com.cts.springboot.exception.DuplicateTradeCodeException;
import com.cts.springboot.exception.InvalidCourseDurationException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.TradeCourse;
import com.cts.springboot.model.TradeCourse.QualificationLevel;
import com.cts.springboot.model.TradeCourse.Status;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.CourseEnrollmentRepository;
import com.cts.springboot.repository.TradeCourseRepository;

@ExtendWith(MockitoExtension.class)
class TradeCourseServiceImplTest {

    @Mock private TradeCourseRepository courseRepository;
    @Mock private CourseEnrollmentRepository enrollmentRepository;
    @Mock private AuditLogRepository auditLogRepository;

    @InjectMocks private TradeCourseServiceImpl service;

    private TradeCourseCreateRequestDTO validCreate() {
        TradeCourseCreateRequestDTO dto = new TradeCourseCreateRequestDTO();
        dto.setCourseName("Electrical Wiring");
        dto.setTradeCode("EW-101");
        dto.setSector("Construction");
        dto.setDurationWeeks(40);
        dto.setClassroomWeeks(15);
        dto.setOjtWeeks(25);
        dto.setQualificationLevel(QualificationLevel.Level2);
        return dto;
    }

    @Test
    void createCourse_success() {
        TradeCourseCreateRequestDTO dto = validCreate();
        when(courseRepository.existsByTradeCodeIgnoreCase("EW-101")).thenReturn(false);
        when(courseRepository.save(any(TradeCourse.class))).thenAnswer(inv -> {
            TradeCourse c = inv.getArgument(0);
            c.setCourseID(1L);
            return c;
        });

        TradeCourseResponseDTO result = service.createCourse(dto);

        assertThat(result.getCourseID()).isEqualTo(1L);
        assertThat(result.getStatus()).isEqualTo(Status.Active);
        assertThat(result.getDurationWeeks()).isEqualTo(40);
        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    void createCourse_durationMismatch_throws() {
        TradeCourseCreateRequestDTO dto = validCreate();
        dto.setOjtWeeks(30); // 15 + 30 = 45 != 40

        assertThatThrownBy(() -> service.createCourse(dto))
                .isInstanceOf(InvalidCourseDurationException.class);
        verify(courseRepository, never()).save(any());
    }

    @Test
    void createCourse_duplicateTradeCode_throws() {
        TradeCourseCreateRequestDTO dto = validCreate();
        when(courseRepository.existsByTradeCodeIgnoreCase("EW-101")).thenReturn(true);

        assertThatThrownBy(() -> service.createCourse(dto))
                .isInstanceOf(DuplicateTradeCodeException.class);
        verify(courseRepository, never()).save(any());
    }

    @Test
    void deleteCourse_withActiveEnrollments_throwsConflict() {
        TradeCourse course = TradeCourse.builder().courseID(1L).tradeCode("EW-101").build();
        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));
        when(enrollmentRepository.existsByCourseIDAndStatusIn(eq(1L), any())).thenReturn(true);

        assertThatThrownBy(() -> service.deleteCourse(1L))
                .isInstanceOf(CourseHasEnrollmentsException.class);
        verify(courseRepository, never()).delete(any());
    }

    @Test
    void deleteCourse_noActiveEnrollments_deletes() {
        TradeCourse course = TradeCourse.builder().courseID(1L).tradeCode("EW-101").build();
        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));
        when(enrollmentRepository.existsByCourseIDAndStatusIn(eq(1L), any())).thenReturn(false);

        service.deleteCourse(1L);

        verify(courseRepository).delete(course);
    }

    @Test
    void getCourseById_notFound_throws() {
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCourseById(99L))
                .isInstanceOf(CourseNotFoundException.class);
    }
}
