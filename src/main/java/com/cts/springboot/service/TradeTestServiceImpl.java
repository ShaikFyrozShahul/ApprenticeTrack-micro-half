package com.cts.springboot.service;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.TradeTestCreateRequestDTO;
import com.cts.springboot.dto.TradeTestResponseDTO;
import com.cts.springboot.dto.TradeTestUpdateRequestDTO;
import com.cts.springboot.exception.AssessorScheduleConflictException;
import com.cts.springboot.exception.BatchCourseMismatchException;
import com.cts.springboot.exception.BatchNotFoundException;
import com.cts.springboot.exception.CourseNotFoundException;
import com.cts.springboot.exception.DuplicateTradeTestException;
import com.cts.springboot.exception.InvalidAssessorException;
import com.cts.springboot.exception.InvalidTradeTestStatusTransitionException;
import com.cts.springboot.exception.TradeTestNotEditableException;
import com.cts.springboot.exception.TradeTestNotFoundException;
import com.cts.springboot.exception.UserNotFoundException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.TradeCourse;
import com.cts.springboot.model.TradeTest;
import com.cts.springboot.model.TradeTest.Status;
import com.cts.springboot.model.TrainingBatch;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.TradeCourseRepository;
import com.cts.springboot.repository.TradeTestRepository;
import com.cts.springboot.repository.TrainingBatchRepository;
import com.cts.springboot.repository.UserRepository;

@Service
public class TradeTestServiceImpl implements TradeTestService {

    private static final String MODULE = "TradeTest";

    /** Allowed status transitions. */
    private static final Map<Status, Set<Status>> ALLOWED_TRANSITIONS = new EnumMap<>(Status.class);
    static {
        ALLOWED_TRANSITIONS.put(Status.Scheduled, Set.of(Status.Conducted, Status.Cancelled));
        ALLOWED_TRANSITIONS.put(Status.Conducted, Set.of(Status.ResultsDeclared));
        ALLOWED_TRANSITIONS.put(Status.ResultsDeclared, Set.of());
        ALLOWED_TRANSITIONS.put(Status.Cancelled, Set.of());
    }

    private final TradeTestRepository tradeTestRepository;
    private final TradeCourseRepository courseRepository;
    private final TrainingBatchRepository batchRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final NotificationDispatcher notificationDispatcher;

    public TradeTestServiceImpl(TradeTestRepository tradeTestRepository,
                                TradeCourseRepository courseRepository,
                                TrainingBatchRepository batchRepository,
                                UserRepository userRepository,
                                AuditLogRepository auditLogRepository,
                                NotificationDispatcher notificationDispatcher) {
        this.tradeTestRepository = tradeTestRepository;
        this.courseRepository = courseRepository;
        this.batchRepository = batchRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.notificationDispatcher = notificationDispatcher;
    }

    @Override
    @Transactional
    public TradeTestResponseDTO createTradeTest(TradeTestCreateRequestDTO dto) {
        TradeCourse course = findCourse(dto.getCourseID());
        TrainingBatch batch = findBatch(dto.getBatchID());
        requireBatchBelongsToCourse(batch, dto.getCourseID());
        User assessor = requireAssessor(dto.getAssessorID());

        if (tradeTestRepository.existsByCourseIDAndBatchIDAndTestDate(
                dto.getCourseID(), dto.getBatchID(), dto.getTestDate())) {
            throw new DuplicateTradeTestException(
                    "A trade test already exists for CourseID=" + dto.getCourseID()
                    + ", BatchID=" + dto.getBatchID() + ", TestDate=" + dto.getTestDate());
        }

        TradeTest test = TradeTest.builder()
                .courseID(dto.getCourseID())
                .batchID(dto.getBatchID())
                .assessorID(dto.getAssessorID())
                .testDate(dto.getTestDate())
                .venueID(dto.getVenueID())
                .status(Status.Scheduled)
                .build();
        TradeTest saved = tradeTestRepository.save(test);

        audit(saved.getAssessorID(),
                "TradeTestScheduled: CourseID=" + saved.getCourseID() + ", BatchID=" + saved.getBatchID()
                + ", TestDate=" + saved.getTestDate() + " [TestID=" + saved.getTestID() + "]");

        notificationDispatcher.notifyUser(assessor.getUserID(),
                "You have been assigned to trade test #" + saved.getTestID() + " for "
                + course.getCourseName() + " on " + saved.getTestDate() + ".",
                com.cts.springboot.model.Notification.Category.Assessment);

        return toResponseDTO(saved, course.getCourseName(), batch.getBatchCode(), assessor.getName());
    }

    @Override
    @Transactional(readOnly = true)
    public TradeTestResponseDTO getTradeTestById(Long testID) {
        TradeTest test = findTest(testID);
        return toResponseDTO(test,
                resolveCourseName(test.getCourseID()),
                resolveBatchCode(test.getBatchID()),
                resolveAssessorName(test.getAssessorID()));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TradeTestResponseDTO> getAllTradeTests(Long courseID, Long batchID, Long assessorID,
                                                       Status status, LocalDate fromDate, LocalDate toDate,
                                                       Pageable pageable) {
        return tradeTestRepository
                .findAllWithFilters(courseID, batchID, assessorID, status, fromDate, toDate, pageable)
                .map(t -> toResponseDTO(t,
                        resolveCourseName(t.getCourseID()),
                        resolveBatchCode(t.getBatchID()),
                        resolveAssessorName(t.getAssessorID())));
    }

    @Override
    @Transactional
    public TradeTestResponseDTO updateTradeTest(Long testID, TradeTestUpdateRequestDTO dto) {
        TradeTest test = findTest(testID);
        if (test.getStatus() != Status.Scheduled) {
            throw new TradeTestNotEditableException(
                    "Only tests in 'Scheduled' status can be updated. Current status: "
                    + test.getStatus() + ". TestID: " + testID);
        }
        User assessor = requireAssessor(dto.getAssessorID());

        test.setAssessorID(dto.getAssessorID());
        test.setTestDate(dto.getTestDate());
        test.setVenueID(dto.getVenueID());
        TradeTest updated = tradeTestRepository.save(test);

        audit(updated.getAssessorID(), "TradeTestUpdated: [TestID=" + updated.getTestID() + "]");

        return toResponseDTO(updated,
                resolveCourseName(updated.getCourseID()),
                resolveBatchCode(updated.getBatchID()),
                assessor.getName());
    }

    @Override
    @Transactional
    public TradeTestResponseDTO updateStatus(Long testID, Status newStatus) {
        TradeTest test = findTest(testID);
        Status current = test.getStatus();

        if (!ALLOWED_TRANSITIONS.getOrDefault(current, Set.of()).contains(newStatus)) {
            throw new InvalidTradeTestStatusTransitionException(
                    "Invalid status transition: " + current + " → " + newStatus
                    + ". TestID: " + testID);
        }

        test.setStatus(newStatus);
        TradeTest updated = tradeTestRepository.save(test);

        audit(updated.getAssessorID(),
                "TradeTestStatusChanged: " + current + " → " + newStatus
                + " [TestID=" + updated.getTestID() + "]");

        return toResponseDTO(updated,
                resolveCourseName(updated.getCourseID()),
                resolveBatchCode(updated.getBatchID()),
                resolveAssessorName(updated.getAssessorID()));
    }

    @Override
    @Transactional
    public TradeTestResponseDTO assignAssessor(Long testID, Long assessorID) {
        TradeTest test = findTest(testID);
        if (test.getStatus() != Status.Scheduled) {
            throw new TradeTestNotEditableException(
                    "Assessors can only be (re)assigned to tests in 'Scheduled' status. Current status: "
                    + test.getStatus() + ". TestID: " + testID);
        }
        User assessor = requireActiveAssessor(assessorID);
        requireNoScheduleConflict(assessorID, test.getTestDate(), testID);

        test.setAssessorID(assessorID);
        TradeTest updated = tradeTestRepository.save(test);

        audit(assessorID, "TradeTestAssessorAssigned: AssessorID=" + assessorID
                + " [TestID=" + updated.getTestID() + "]");

        notificationDispatcher.notifyUser(assessor.getUserID(),
                "You have been assigned as assessor for trade test #" + updated.getTestID()
                + " on " + updated.getTestDate() + ".",
                com.cts.springboot.model.Notification.Category.Assessment);

        return toResponseDTO(updated,
                resolveCourseName(updated.getCourseID()),
                resolveBatchCode(updated.getBatchID()),
                assessor.getName());
    }

    // ── Business rules ───────────────────────────────────────────────────────
    private void requireBatchBelongsToCourse(TrainingBatch batch, Long courseID) {
        if (!batch.getCourseID().equals(courseID)) {
            throw new BatchCourseMismatchException(
                    "Batch " + batch.getBatchID() + " does not belong to course " + courseID);
        }
    }

    private User requireAssessor(Long assessorID) {
        User user = userRepository.findById(assessorID)
                .orElseThrow(() -> new UserNotFoundException("User not found with ID: " + assessorID));
        if (user.getRole() != User.Role.Assessor) {
            throw new InvalidAssessorException(
                    "User " + assessorID + " is not an Assessor (role: " + user.getRole() + ")");
        }
        return user;
    }

    /** Assessor must exist, hold the Assessor role, and be Active (qualified for assignment). */
    private User requireActiveAssessor(Long assessorID) {
        User assessor = requireAssessor(assessorID);
        if (assessor.getStatus() != User.Status.Active) {
            throw new InvalidAssessorException(
                    "Assessor " + assessorID + " is not active (status: " + assessor.getStatus() + ")");
        }
        return assessor;
    }

    private void requireNoScheduleConflict(Long assessorID, LocalDate testDate, Long excludeTestID) {
        long conflicts = tradeTestRepository.countScheduleConflicts(
                assessorID, testDate, Status.Cancelled, excludeTestID);
        if (conflicts > 0) {
            throw new AssessorScheduleConflictException(
                    "Assessor " + assessorID + " is already assigned to another test on " + testDate + ".");
        }
    }

    // ── Lookups & mapping ────────────────────────────────────────────────────
    private TradeCourse findCourse(Long courseID) {
        return courseRepository.findById(courseID)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with ID: " + courseID));
    }

    private TrainingBatch findBatch(Long batchID) {
        return batchRepository.findById(batchID)
                .orElseThrow(() -> new BatchNotFoundException("Batch not found with ID: " + batchID));
    }

    private TradeTest findTest(Long testID) {
        return tradeTestRepository.findById(testID)
                .orElseThrow(() -> new TradeTestNotFoundException("Trade test not found with ID: " + testID));
    }

    private String resolveCourseName(Long courseID) {
        return courseRepository.findById(courseID).map(TradeCourse::getCourseName).orElse(null);
    }

    private String resolveBatchCode(Long batchID) {
        return batchRepository.findById(batchID).map(TrainingBatch::getBatchCode).orElse(null);
    }

    private String resolveAssessorName(Long assessorID) {
        return userRepository.findById(assessorID).map(User::getName).orElse(null);
    }

    private void audit(Long userID, String action) {
        auditLogRepository.save(AuditLog.builder()
                .userID(userID).action(action).module(MODULE).build());
    }

    private TradeTestResponseDTO toResponseDTO(TradeTest t, String courseName,
                                               String batchCode, String assessorName) {
        return TradeTestResponseDTO.builder()
                .testID(t.getTestID())
                .courseID(t.getCourseID())
                .courseName(courseName)
                .batchID(t.getBatchID())
                .batchCode(batchCode)
                .assessorID(t.getAssessorID())
                .assessorName(assessorName)
                .testDate(t.getTestDate())
                .venueID(t.getVenueID())
                .status(t.getStatus())
                .build();
    }
}
