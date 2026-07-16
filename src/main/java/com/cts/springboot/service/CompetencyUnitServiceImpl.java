package com.cts.springboot.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.CompetencyUnitCreateRequestDTO;
import com.cts.springboot.dto.CompetencyUnitResponseDTO;
import com.cts.springboot.dto.CompetencyUnitUpdateRequestDTO;
import com.cts.springboot.exception.CompetencyUnitInUseException;
import com.cts.springboot.exception.CompetencyUnitNotFoundException;
import com.cts.springboot.exception.CourseNotFoundException;
import com.cts.springboot.exception.DuplicateUnitCodeException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.CompetencyUnit;
import com.cts.springboot.model.CompetencyUnit.Status;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.CompetencyResultRepository;
import com.cts.springboot.repository.CompetencyUnitRepository;
import com.cts.springboot.repository.TradeCourseRepository;

@Service
public class CompetencyUnitServiceImpl implements CompetencyUnitService {

    private static final String MODULE = "CompetencyUnit";

    private final CompetencyUnitRepository unitRepository;
    private final TradeCourseRepository courseRepository;
    private final CompetencyResultRepository resultRepository;
    private final AuditLogRepository auditLogRepository;

    public CompetencyUnitServiceImpl(CompetencyUnitRepository unitRepository,
                                     TradeCourseRepository courseRepository,
                                     CompetencyResultRepository resultRepository,
                                     AuditLogRepository auditLogRepository) {
        this.unitRepository = unitRepository;
        this.courseRepository = courseRepository;
        this.resultRepository = resultRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional
    public CompetencyUnitResponseDTO createUnit(CompetencyUnitCreateRequestDTO dto) {
        ensureCourseExists(dto.getCourseID());
        if (unitRepository.existsByCourseIDAndUnitCodeIgnoreCase(dto.getCourseID(), dto.getUnitCode())) {
            throw new DuplicateUnitCodeException(
                    "Unit code '" + dto.getUnitCode() + "' already exists in course " + dto.getCourseID());
        }
        CompetencyUnit unit = CompetencyUnit.builder()
                .courseID(dto.getCourseID())
                .unitName(dto.getUnitName())
                .unitCode(dto.getUnitCode())
                .performanceCriteria(dto.getPerformanceCriteria())
                .evidenceRequired(dto.getEvidenceRequired())
                .assessmentMethod(dto.getAssessmentMethod())
                .status(Status.Active)
                .build();
        CompetencyUnit saved = unitRepository.save(unit);
        audit("CompetencyUnitCreated: " + saved.getUnitCode() + " [CourseID=" + saved.getCourseID() + "]");
        return toResponseDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CompetencyUnitResponseDTO getUnitById(Long unitID) {
        return toResponseDTO(findUnit(unitID));
    }

    @Override
    @Transactional
    public CompetencyUnitResponseDTO updateUnit(Long unitID, CompetencyUnitUpdateRequestDTO dto) {
        CompetencyUnit unit = findUnit(unitID);
        if (!unit.getUnitCode().equalsIgnoreCase(dto.getUnitCode())
                && unitRepository.existsByCourseIDAndUnitCodeIgnoreCase(unit.getCourseID(), dto.getUnitCode())) {
            throw new DuplicateUnitCodeException(
                    "Unit code '" + dto.getUnitCode() + "' already exists in course " + unit.getCourseID());
        }
        unit.setUnitName(dto.getUnitName());
        unit.setUnitCode(dto.getUnitCode());
        unit.setPerformanceCriteria(dto.getPerformanceCriteria());
        unit.setEvidenceRequired(dto.getEvidenceRequired());
        unit.setAssessmentMethod(dto.getAssessmentMethod());
        unit.setStatus(dto.getStatus());
        CompetencyUnit updated = unitRepository.save(unit);
        audit("CompetencyUnitUpdated: " + updated.getUnitCode());
        return toResponseDTO(updated);
    }

    @Override
    @Transactional
    public void deleteUnit(Long unitID) {
        CompetencyUnit unit = findUnit(unitID);
        if (resultRepository.existsByUnitID(unitID)) {
            throw new CompetencyUnitInUseException(
                    "Competency unit '" + unit.getUnitCode()
                    + "' cannot be deleted while linked to assessment results.");
        }
        unitRepository.delete(unit);
        audit("CompetencyUnitDeleted: " + unit.getUnitCode());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CompetencyUnitResponseDTO> getAllUnits(Long courseID, Status status, Pageable pageable) {
        return unitRepository.findAllWithFilters(courseID, status, pageable)
                .map(this::toResponseDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompetencyUnitResponseDTO> getUnitsByCourse(Long courseID) {
        ensureCourseExists(courseID);
        return unitRepository.findByCourseID(courseID).stream()
                .map(this::toResponseDTO).collect(Collectors.toList());
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private void ensureCourseExists(Long courseID) {
        if (!courseRepository.existsById(courseID)) {
            throw new CourseNotFoundException("Trade course not found with ID: " + courseID);
        }
    }

    private CompetencyUnit findUnit(Long unitID) {
        return unitRepository.findById(unitID)
                .orElseThrow(() -> new CompetencyUnitNotFoundException(
                        "Competency unit not found with ID: " + unitID));
    }

    private void audit(String action) {
        auditLogRepository.save(AuditLog.builder()
                .userID(0L).action(action).module(MODULE).build());
    }

    private CompetencyUnitResponseDTO toResponseDTO(CompetencyUnit u) {
        return CompetencyUnitResponseDTO.builder()
                .unitID(u.getUnitID())
                .courseID(u.getCourseID())
                .unitName(u.getUnitName())
                .unitCode(u.getUnitCode())
                .performanceCriteria(u.getPerformanceCriteria())
                .evidenceRequired(u.getEvidenceRequired())
                .assessmentMethod(u.getAssessmentMethod())
                .status(u.getStatus())
                .build();
    }
}
