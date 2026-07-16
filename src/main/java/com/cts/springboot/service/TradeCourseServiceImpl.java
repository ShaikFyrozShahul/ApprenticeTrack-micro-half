package com.cts.springboot.service;

import java.util.EnumSet;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.TradeCourseCreateRequestDTO;
import com.cts.springboot.dto.TradeCourseResponseDTO;
import com.cts.springboot.dto.TradeCourseUpdateRequestDTO;
import com.cts.springboot.exception.CourseHasEnrollmentsException;
import com.cts.springboot.exception.CourseNotFoundException;
import com.cts.springboot.exception.DuplicateTradeCodeException;
import com.cts.springboot.exception.InvalidCourseDurationException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.CourseEnrollment;
import com.cts.springboot.model.TradeCourse;
import com.cts.springboot.model.TradeCourse.QualificationLevel;
import com.cts.springboot.model.TradeCourse.Status;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.CourseEnrollmentRepository;
import com.cts.springboot.repository.TradeCourseRepository;

@Service
public class TradeCourseServiceImpl implements TradeCourseService {

    private static final String MODULE = "TradeCourse";

    /** Enrollment statuses that count as "active" and block course deletion. */
    private static final Set<CourseEnrollment.Status> ACTIVE_ENROLLMENT_STATUSES = EnumSet.of(
            CourseEnrollment.Status.Enrolled,
            CourseEnrollment.Status.OJTInProgress,
            CourseEnrollment.Status.AssessmentPending);

    private final TradeCourseRepository courseRepository;
    private final CourseEnrollmentRepository enrollmentRepository;
    private final AuditLogRepository auditLogRepository;

    public TradeCourseServiceImpl(TradeCourseRepository courseRepository,
                                  CourseEnrollmentRepository enrollmentRepository,
                                  AuditLogRepository auditLogRepository) {
        this.courseRepository = courseRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional
    public TradeCourseResponseDTO createCourse(TradeCourseCreateRequestDTO dto) {
        validateDuration(dto.getDurationWeeks(), dto.getClassroomWeeks(), dto.getOjtWeeks());
        if (courseRepository.existsByTradeCodeIgnoreCase(dto.getTradeCode())) {
            throw new DuplicateTradeCodeException(
                    "Trade course with code '" + dto.getTradeCode() + "' already exists");
        }
        TradeCourse course = TradeCourse.builder()
                .courseName(dto.getCourseName())
                .tradeCode(dto.getTradeCode())
                .sector(dto.getSector())
                .durationWeeks(dto.getDurationWeeks())
                .classroomWeeks(dto.getClassroomWeeks())
                .ojtWeeks(dto.getOjtWeeks())
                .qualificationLevel(dto.getQualificationLevel())
                .status(Status.Active)
                .build();
        TradeCourse saved = courseRepository.save(course);
        audit("TradeCourseCreated: " + saved.getTradeCode());
        return toResponseDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public TradeCourseResponseDTO getCourseById(Long courseID) {
        return toResponseDTO(findCourse(courseID));
    }

    @Override
    @Transactional
    public TradeCourseResponseDTO updateCourse(Long courseID, TradeCourseUpdateRequestDTO dto) {
        validateDuration(dto.getDurationWeeks(), dto.getClassroomWeeks(), dto.getOjtWeeks());
        TradeCourse course = findCourse(courseID);
        if (!course.getTradeCode().equalsIgnoreCase(dto.getTradeCode())
                && courseRepository.existsByTradeCodeIgnoreCase(dto.getTradeCode())) {
            throw new DuplicateTradeCodeException(
                    "Trade course with code '" + dto.getTradeCode() + "' already exists");
        }
        course.setCourseName(dto.getCourseName());
        course.setTradeCode(dto.getTradeCode());
        course.setSector(dto.getSector());
        course.setDurationWeeks(dto.getDurationWeeks());
        course.setClassroomWeeks(dto.getClassroomWeeks());
        course.setOjtWeeks(dto.getOjtWeeks());
        course.setQualificationLevel(dto.getQualificationLevel());
        course.setStatus(dto.getStatus());
        TradeCourse updated = courseRepository.save(course);
        audit("TradeCourseUpdated: " + updated.getTradeCode());
        return toResponseDTO(updated);
    }

    @Override
    @Transactional
    public void deleteCourse(Long courseID) {
        TradeCourse course = findCourse(courseID);
        if (enrollmentRepository.existsByCourseIDAndStatusIn(courseID, ACTIVE_ENROLLMENT_STATUSES)) {
            throw new CourseHasEnrollmentsException(
                    "Trade course '" + course.getTradeCode()
                    + "' cannot be deleted while active enrollments exist.");
        }
        courseRepository.delete(course);
        audit("TradeCourseDeleted: " + course.getTradeCode());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TradeCourseResponseDTO> getAllCourses(String sector, QualificationLevel qualificationLevel,
                                                      Status status, Pageable pageable) {
        return courseRepository.findAllWithFilters(sector, qualificationLevel, status, pageable)
                .map(this::toResponseDTO);
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private void validateDuration(Integer duration, Integer classroom, Integer ojt) {
        if (duration == null || classroom == null || ojt == null) {
            return; // bean validation handles null; guard against NPE here
        }
        if (duration != classroom + ojt) {
            throw new InvalidCourseDurationException(
                    "DurationWeeks (" + duration + ") must equal ClassroomWeeks (" + classroom
                    + ") + OJTWeeks (" + ojt + ") = " + (classroom + ojt));
        }
    }

    private TradeCourse findCourse(Long courseID) {
        return courseRepository.findById(courseID)
                .orElseThrow(() -> new CourseNotFoundException("Trade course not found with ID: " + courseID));
    }

    private void audit(String action) {
        auditLogRepository.save(AuditLog.builder()
                .userID(0L).action(action).module(MODULE).build());
    }

    private TradeCourseResponseDTO toResponseDTO(TradeCourse c) {
        return TradeCourseResponseDTO.builder()
                .courseID(c.getCourseID())
                .courseName(c.getCourseName())
                .tradeCode(c.getTradeCode())
                .sector(c.getSector())
                .durationWeeks(c.getDurationWeeks())
                .classroomWeeks(c.getClassroomWeeks())
                .ojtWeeks(c.getOjtWeeks())
                .qualificationLevel(c.getQualificationLevel())
                .status(c.getStatus())
                .build();
    }
}
