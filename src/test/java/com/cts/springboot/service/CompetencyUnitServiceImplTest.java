package com.cts.springboot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.cts.springboot.dto.CompetencyUnitCreateRequestDTO;
import com.cts.springboot.dto.CompetencyUnitResponseDTO;
import com.cts.springboot.dto.CompetencyUnitUpdateRequestDTO;
import com.cts.springboot.exception.CompetencyUnitInUseException;
import com.cts.springboot.exception.CompetencyUnitNotFoundException;
import com.cts.springboot.exception.CourseNotFoundException;
import com.cts.springboot.exception.DuplicateUnitCodeException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.CompetencyUnit;
import com.cts.springboot.model.CompetencyUnit.AssessmentMethod;
import com.cts.springboot.model.CompetencyUnit.Status;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.CompetencyResultRepository;
import com.cts.springboot.repository.CompetencyUnitRepository;
import com.cts.springboot.repository.TradeCourseRepository;

@ExtendWith(MockitoExtension.class)
class CompetencyUnitServiceImplTest {

    @Mock private CompetencyUnitRepository unitRepository;
    @Mock private TradeCourseRepository courseRepository;
    @Mock private CompetencyResultRepository resultRepository;
    @Mock private AuditLogRepository auditLogRepository;

    @InjectMocks private CompetencyUnitServiceImpl service;

    private CompetencyUnitCreateRequestDTO validCreate() {
        CompetencyUnitCreateRequestDTO dto = new CompetencyUnitCreateRequestDTO();
        dto.setCourseID(1L);
        dto.setUnitName("Install Circuit Breakers");
        dto.setUnitCode("U-01");
        dto.setPerformanceCriteria("Correctly install per code");
        dto.setEvidenceRequired("Photo + supervisor sign-off");
        dto.setAssessmentMethod(AssessmentMethod.Practical);
        return dto;
    }

    @Test
    void createUnit_success() {
        CompetencyUnitCreateRequestDTO dto = validCreate();
        when(courseRepository.existsById(1L)).thenReturn(true);
        when(unitRepository.existsByCourseIDAndUnitCodeIgnoreCase(1L, "U-01")).thenReturn(false);
        when(unitRepository.save(any(CompetencyUnit.class))).thenAnswer(inv -> {
            CompetencyUnit u = inv.getArgument(0);
            u.setUnitID(5L);
            return u;
        });

        CompetencyUnitResponseDTO result = service.createUnit(dto);

        assertThat(result.getUnitID()).isEqualTo(5L);
        assertThat(result.getStatus()).isEqualTo(Status.Active);
        assertThat(result.getAssessmentMethod()).isEqualTo(AssessmentMethod.Practical);
        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    void createUnit_courseNotFound_throws() {
        CompetencyUnitCreateRequestDTO dto = validCreate();
        when(courseRepository.existsById(1L)).thenReturn(false);

        assertThatThrownBy(() -> service.createUnit(dto))
                .isInstanceOf(CourseNotFoundException.class);
        verify(unitRepository, never()).save(any());
    }

    @Test
    void createUnit_duplicateUnitCodeWithinCourse_throws() {
        CompetencyUnitCreateRequestDTO dto = validCreate();
        when(courseRepository.existsById(1L)).thenReturn(true);
        when(unitRepository.existsByCourseIDAndUnitCodeIgnoreCase(1L, "U-01")).thenReturn(true);

        assertThatThrownBy(() -> service.createUnit(dto))
                .isInstanceOf(DuplicateUnitCodeException.class);
        verify(unitRepository, never()).save(any());
    }

    @Test
    void updateUnit_duplicateNewCode_throws() {
        CompetencyUnit existing = CompetencyUnit.builder()
                .unitID(5L).courseID(1L).unitCode("U-01").unitName("Old").build();
        when(unitRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(unitRepository.existsByCourseIDAndUnitCodeIgnoreCase(1L, "U-02")).thenReturn(true);

        CompetencyUnitUpdateRequestDTO dto = new CompetencyUnitUpdateRequestDTO();
        dto.setUnitName("New");
        dto.setUnitCode("U-02");
        dto.setAssessmentMethod(AssessmentMethod.Written);
        dto.setStatus(Status.Active);

        assertThatThrownBy(() -> service.updateUnit(5L, dto))
                .isInstanceOf(DuplicateUnitCodeException.class);
        verify(unitRepository, never()).save(any());
    }

    @Test
    void deleteUnit_linkedToResults_throwsConflict() {
        CompetencyUnit unit = CompetencyUnit.builder().unitID(5L).courseID(1L).unitCode("U-01").build();
        when(unitRepository.findById(5L)).thenReturn(Optional.of(unit));
        when(resultRepository.existsByUnitID(5L)).thenReturn(true);

        assertThatThrownBy(() -> service.deleteUnit(5L))
                .isInstanceOf(CompetencyUnitInUseException.class);
        verify(unitRepository, never()).delete(any());
    }

    @Test
    void deleteUnit_notLinked_deletes() {
        CompetencyUnit unit = CompetencyUnit.builder().unitID(5L).courseID(1L).unitCode("U-01").build();
        when(unitRepository.findById(5L)).thenReturn(Optional.of(unit));
        when(resultRepository.existsByUnitID(5L)).thenReturn(false);

        service.deleteUnit(5L);

        verify(unitRepository).delete(unit);
    }

    @Test
    void getUnitById_notFound_throws() {
        when(unitRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getUnitById(99L))
                .isInstanceOf(CompetencyUnitNotFoundException.class);
    }

    @Test
    void getUnitsByCourse_courseNotFound_throws() {
        when(courseRepository.existsById(1L)).thenReturn(false);

        assertThatThrownBy(() -> service.getUnitsByCourse(1L))
                .isInstanceOf(CourseNotFoundException.class);
    }

    @Test
    void getUnitsByCourse_returnsMappedUnits() {
        when(courseRepository.existsById(1L)).thenReturn(true);
        when(unitRepository.findByCourseID(1L)).thenReturn(List.of(
                CompetencyUnit.builder().unitID(5L).courseID(1L).unitCode("U-01")
                        .unitName("A").assessmentMethod(AssessmentMethod.Practical)
                        .status(Status.Active).build()));

        List<CompetencyUnitResponseDTO> result = service.getUnitsByCourse(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getUnitCode()).isEqualTo("U-01");
    }
}
