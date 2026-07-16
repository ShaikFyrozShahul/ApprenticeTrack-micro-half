package com.cts.springboot.service;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.EnrollmentCreateRequestDTO;
import com.cts.springboot.dto.EnrollmentResponseDTO;
import com.cts.springboot.exception.BatchFullException;
import com.cts.springboot.exception.BatchNotFoundException;
import com.cts.springboot.exception.CourseNotFoundException;
import com.cts.springboot.exception.DuplicateEnrollmentException;
import com.cts.springboot.exception.EnrollmentNotFoundException;
import com.cts.springboot.exception.InvalidEnrollmentStatusTransitionException;
import com.cts.springboot.exception.TraineeNotFoundException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.CourseEnrollment;
import com.cts.springboot.model.CourseEnrollment.Status;
import com.cts.springboot.model.Trainee;
import com.cts.springboot.model.TradeCourse;
import com.cts.springboot.model.TrainingBatch;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.CourseEnrollmentRepository;
import com.cts.springboot.repository.TradeCourseRepository;
import com.cts.springboot.repository.TraineeRepository;
import com.cts.springboot.repository.TrainingBatchRepository;

@Service
public class EnrollmentServiceImpl implements EnrollmentService {

    private static final String MODULE = "Enrollment";

    /** Allowed forward transitions; Withdrawn is reachable from any non-terminal state. */
    private static final Map<Status, Set<Status>> ALLOWED_TRANSITIONS = new EnumMap<>(Status.class);
    static {
        ALLOWED_TRANSITIONS.put(Status.Enrolled, Set.of(Status.OJTInProgress, Status.Withdrawn));
        ALLOWED_TRANSITIONS.put(Status.OJTInProgress, Set.of(Status.AssessmentPending, Status.Withdrawn));
        ALLOWED_TRANSITIONS.put(Status.AssessmentPending, Set.of(Status.Completed, Status.Withdrawn));
        ALLOWED_TRANSITIONS.put(Status.Completed, Set.of());
        ALLOWED_TRANSITIONS.put(Status.Withdrawn, Set.of());
    }

    private final CourseEnrollmentRepository enrollmentRepository;
    private final TraineeRepository traineeRepository;
    private final TradeCourseRepository courseRepository;
    private final TrainingBatchRepository batchRepository;
    private final AuditLogRepository auditLogRepository;
    private final NotificationDispatcher notificationDispatcher;

    public EnrollmentServiceImpl(CourseEnrollmentRepository enrollmentRepository,
                                 TraineeRepository traineeRepository,
                                 TradeCourseRepository courseRepository,
                                 TrainingBatchRepository batchRepository,
                                 AuditLogRepository auditLogRepository,
                                 NotificationDispatcher notificationDispatcher) {
        this.enrollmentRepository = enrollmentRepository;
        this.traineeRepository = traineeRepository;
        this.courseRepository = courseRepository;
        this.batchRepository = batchRepository;
        this.auditLogRepository = auditLogRepository;
        this.notificationDispatcher = notificationDispatcher;
    }

    @Override
    @Transactional
    public EnrollmentResponseDTO createEnrollment(EnrollmentCreateRequestDTO dto) {
        Trainee trainee = findTrainee(dto.getTraineeID());
        TradeCourse course = findCourse(dto.getCourseID());
        TrainingBatch batch = findBatch(dto.getBatchID());

        if (enrollmentRepository.existsByTraineeIDAndCourseIDAndBatchID(
                dto.getTraineeID(), dto.getCourseID(), dto.getBatchID())) {
            throw new DuplicateEnrollmentException(
                    "Enrollment already exists for TraineeID=" + dto.getTraineeID()
                    + ", CourseID=" + dto.getCourseID() + ", BatchID=" + dto.getBatchID());
        }

        long enrolled = enrollmentRepository.countByBatchID(batch.getBatchID());
        if (enrolled >= batch.getCapacity()) {
            throw new BatchFullException("Batch is full (capacity " + batch.getCapacity()
                    + "). BatchID: " + batch.getBatchID());
        }

        LocalDate enrollmentDate = dto.getEnrollmentDate() != null
                ? dto.getEnrollmentDate() : LocalDate.now();

        LocalDate expectedCompletionDate = course.getDurationWeeks() != null
                ? enrollmentDate.plusWeeks(course.getDurationWeeks()) : null;
        LocalDate ojtStartDate = course.getClassroomWeeks() != null
                ? enrollmentDate.plusWeeks(course.getClassroomWeeks()) : null;

        CourseEnrollment enrollment = CourseEnrollment.builder()
                .traineeID(dto.getTraineeID())
                .courseID(dto.getCourseID())
                .batchID(dto.getBatchID())
                .enrollmentDate(enrollmentDate)
                .expectedCompletionDate(expectedCompletionDate)
                .ojtStartDate(ojtStartDate)
                .status(Status.Enrolled)
                .build();

        CourseEnrollment saved = enrollmentRepository.save(enrollment);
        auditLogRepository.save(AuditLog.builder()
                .userID(saved.getTraineeID())
                .action("EnrollmentCreated: TraineeID=" + saved.getTraineeID()
                        + ", CourseID=" + saved.getCourseID() + ", BatchID=" + saved.getBatchID()
                        + " [EnrollmentID=" + saved.getEnrollmentID() + "]")
                .module(MODULE).build());

        notificationDispatcher.notifyTrainee(saved.getTraineeID(),
                "You have been enrolled in course " + course.getCourseName() + ".",
                com.cts.springboot.model.Notification.Category.Enrollment);

        return toResponseDTO(saved, trainee.getName(), course.getCourseName());
    }

    @Override
    @Transactional(readOnly = true)
    public EnrollmentResponseDTO getEnrollmentById(Long enrollmentID) {
        CourseEnrollment enrollment = findEnrollment(enrollmentID);
        return toResponseDTO(enrollment,
                resolveTraineeName(enrollment.getTraineeID()),
                resolveCourseName(enrollment.getCourseID()));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EnrollmentResponseDTO> getAllEnrollments(Long traineeID, Long courseID,
                                                         Long batchID, Status status, Pageable pageable) {
        return enrollmentRepository
                .findAllWithFilters(traineeID, courseID, batchID, status, pageable)
                .map(e -> toResponseDTO(e,
                        resolveTraineeName(e.getTraineeID()),
                        resolveCourseName(e.getCourseID())));
    }

    @Override
    @Transactional
    public EnrollmentResponseDTO updateStatus(Long enrollmentID, Status newStatus) {
        CourseEnrollment enrollment = findEnrollment(enrollmentID);
        Status current = enrollment.getStatus();

        if (!ALLOWED_TRANSITIONS.getOrDefault(current, Set.of()).contains(newStatus)) {
            throw new InvalidEnrollmentStatusTransitionException(
                    "Invalid status transition: " + current + " → " + newStatus
                    + ". EnrollmentID: " + enrollmentID);
        }

        enrollment.setStatus(newStatus);
        CourseEnrollment updated = enrollmentRepository.save(enrollment);
        auditLogRepository.save(AuditLog.builder()
                .userID(updated.getTraineeID())
                .action("EnrollmentStatusChanged: " + current + " → " + newStatus
                        + " [EnrollmentID=" + updated.getEnrollmentID() + "]")
                .module(MODULE).build());

        notificationDispatcher.notifyTrainee(updated.getTraineeID(),
                "Your enrollment status changed to " + newStatus + ".",
                com.cts.springboot.model.Notification.Category.Enrollment);

        return toResponseDTO(updated,
                resolveTraineeName(updated.getTraineeID()),
                resolveCourseName(updated.getCourseID()));
    }

    // ── Helpers ────────────────────────────────────────────────────────────────
    private Trainee findTrainee(Long traineeID) {
        return traineeRepository.findById(traineeID)
                .orElseThrow(() -> new TraineeNotFoundException("Trainee not found with ID: " + traineeID));
    }

    private TradeCourse findCourse(Long courseID) {
        return courseRepository.findById(courseID)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with ID: " + courseID));
    }

    private TrainingBatch findBatch(Long batchID) {
        return batchRepository.findById(batchID)
                .orElseThrow(() -> new BatchNotFoundException("Batch not found with ID: " + batchID));
    }

    private CourseEnrollment findEnrollment(Long enrollmentID) {
        return enrollmentRepository.findById(enrollmentID)
                .orElseThrow(() -> new EnrollmentNotFoundException("Enrollment not found with ID: " + enrollmentID));
    }

    private String resolveTraineeName(Long traineeID) {
        return traineeRepository.findById(traineeID).map(Trainee::getName).orElse(null);
    }

    private String resolveCourseName(Long courseID) {
        return courseRepository.findById(courseID).map(TradeCourse::getCourseName).orElse(null);
    }

    private EnrollmentResponseDTO toResponseDTO(CourseEnrollment e, String traineeName, String courseName) {
        return EnrollmentResponseDTO.builder()
                .enrollmentID(e.getEnrollmentID())
                .traineeID(e.getTraineeID())
                .traineeName(traineeName)
                .courseID(e.getCourseID())
                .courseName(courseName)
                .batchID(e.getBatchID())
                .enrollmentDate(e.getEnrollmentDate())
                .expectedCompletionDate(e.getExpectedCompletionDate())
                .ojtStartDate(e.getOjtStartDate())
                .status(e.getStatus())
                .build();
    }
}
