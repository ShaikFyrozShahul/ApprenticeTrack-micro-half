package com.cts.springboot.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.CertificateGenerateRequestDTO;
import com.cts.springboot.dto.CertificateResponseDTO;
import com.cts.springboot.exception.CertificateNotFoundException;
import com.cts.springboot.exception.CertificateNotRevocableException;
import com.cts.springboot.exception.CourseNotFoundException;
import com.cts.springboot.exception.DuplicateCertificateException;
import com.cts.springboot.exception.NoPassingResultException;
import com.cts.springboot.exception.TraineeNotFoundException;
import com.cts.springboot.exception.UserNotFoundException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.TradeCertificate;
import com.cts.springboot.model.TradeCertificate.Status;
import com.cts.springboot.model.TradeCourse;
import com.cts.springboot.model.TradeCourse.QualificationLevel;
import com.cts.springboot.model.TradeTestResult;
import com.cts.springboot.model.Trainee;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.TradeCertificateRepository;
import com.cts.springboot.repository.TradeCourseRepository;
import com.cts.springboot.repository.TradeTestRepository;
import com.cts.springboot.repository.TradeTestResultRepository;
import com.cts.springboot.repository.TraineeRepository;
import com.cts.springboot.repository.UserRepository;

@Service
public class CertificateServiceImpl implements CertificateService {

    private static final String MODULE = "Certification";

    private final TradeCertificateRepository certificateRepository;
    private final TradeTestResultRepository resultRepository;
    private final TradeTestRepository tradeTestRepository;
    private final TraineeRepository traineeRepository;
    private final TradeCourseRepository courseRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final NotificationDispatcher notificationDispatcher;

    public CertificateServiceImpl(TradeCertificateRepository certificateRepository,
                                  TradeTestResultRepository resultRepository,
                                  TradeTestRepository tradeTestRepository,
                                  TraineeRepository traineeRepository,
                                  TradeCourseRepository courseRepository,
                                  UserRepository userRepository,
                                  AuditLogRepository auditLogRepository,
                                  NotificationDispatcher notificationDispatcher) {
        this.certificateRepository = certificateRepository;
        this.resultRepository = resultRepository;
        this.tradeTestRepository = tradeTestRepository;
        this.traineeRepository = traineeRepository;
        this.courseRepository = courseRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.notificationDispatcher = notificationDispatcher;
    }

    @Override
    @Transactional
    public CertificateResponseDTO generate(CertificateGenerateRequestDTO dto, String actorEmail) {
        User actor = findUser(actorEmail);
        Trainee trainee = findTrainee(dto.getTraineeID());
        TradeCourse course = findCourse(dto.getCourseID());

        requirePassingResult(dto.getTraineeID(), dto.getCourseID());

        if (certificateRepository.existsByTraineeIDAndCourseID(dto.getTraineeID(), dto.getCourseID())) {
            throw new DuplicateCertificateException(
                    "A certificate already exists for TraineeID=" + dto.getTraineeID()
                    + ", CourseID=" + dto.getCourseID());
        }

        String certificateNumber = generateCertificateNumber(course);

        TradeCertificate certificate = TradeCertificate.builder()
                .traineeID(dto.getTraineeID())
                .courseID(dto.getCourseID())
                .certificateNumber(certificateNumber)
                .issuedDate(LocalDate.now())
                .qualificationLevel(course.getQualificationLevel())
                .issuedByID(actor.getUserID())
                .status(Status.Issued)
                .build();
        TradeCertificate saved = certificateRepository.save(certificate);

        audit(actor.getUserID(), "CertificateGenerated: " + saved.getCertificateNumber()
                + ", TraineeID=" + saved.getTraineeID() + ", CourseID=" + saved.getCourseID()
                + " [CertificateID=" + saved.getCertificateID() + "]");

        notificationDispatcher.notifyTrainee(saved.getTraineeID(),
                "Your trade certificate " + saved.getCertificateNumber() + " for "
                + course.getCourseName() + " has been issued.",
                com.cts.springboot.model.Notification.Category.Certification);

        return toResponseDTO(saved, trainee.getName(), course.getCourseName(), actor.getName());
    }

    @Override
    @Transactional(readOnly = true)
    public CertificateResponseDTO getById(Long certificateID) {
        return toResponseDTO(findCertificate(certificateID));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CertificateResponseDTO> getCertificates(Long traineeID, Long courseID,
                                                        QualificationLevel qualificationLevel, Status status,
                                                        Pageable pageable) {
        return certificateRepository
                .findAllWithFilters(traineeID, courseID, qualificationLevel, status, pageable)
                .map(this::toResponseDTO);
    }

    @Override
    @Transactional
    public CertificateResponseDTO revoke(Long certificateID, String revocationReason, String actorEmail) {
        User actor = findUser(actorEmail);
        TradeCertificate certificate = findCertificate(certificateID);

        if (certificate.getStatus() != Status.Issued) {
            throw new CertificateNotRevocableException(
                    "Only Issued certificates can be revoked. Current status: "
                    + certificate.getStatus() + ". CertificateID: " + certificateID);
        }
        certificate.setStatus(Status.Revoked);
        certificate.setRevocationReason(revocationReason);
        certificateRepository.save(certificate);

        audit(actor.getUserID(), "CertificateRevoked: " + certificate.getCertificateNumber()
                + ", reason=" + revocationReason + " [CertificateID=" + certificateID + "]");

        return toResponseDTO(certificate);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] downloadPdf(Long certificateID) {
        TradeCertificate c = findCertificate(certificateID);
        String traineeName = resolveTraineeName(c.getTraineeID());
        String courseName = resolveCourseName(c.getCourseID());
        String issuedByName = resolveUserName(c.getIssuedByID());

        List<String> lines = List.of(
                "TRADE CERTIFICATE",
                "",
                "Certificate Number : " + c.getCertificateNumber(),
                "Awarded To         : " + safe(traineeName),
                "Course             : " + safe(courseName),
                "Qualification Level: " + c.getQualificationLevel(),
                "Issued Date        : " + c.getIssuedDate(),
                "Issuing Authority  : " + safe(issuedByName),
                "Status             : " + c.getStatus());
        return SimplePdfWriter.singlePage(lines);
    }

    // ── Business rules ───────────────────────────────────────────────────────
    private void requirePassingResult(Long traineeID, Long courseID) {
        List<TradeTestResult> passes = resultRepository.findByTraineeIDAndOverallOutcomeAndStatus(
                traineeID, TradeTestResult.OverallOutcome.Pass, TradeTestResult.Status.Published);
        boolean hasForCourse = passes.stream().anyMatch(r ->
                tradeTestRepository.findById(r.getTestID())
                        .map(t -> t.getCourseID().equals(courseID))
                        .orElse(false));
        if (!hasForCourse) {
            throw new NoPassingResultException(
                    "Trainee " + traineeID + " has no published passing trade-test result for course "
                    + courseID);
        }
    }

    private String generateCertificateNumber(TradeCourse course) {
        long sequence = certificateRepository.countByCourseID(course.getCourseID()) + 1;
        int year = LocalDate.now().getYear();
        return String.format("CERT-%s-%d-%04d", course.getTradeCode(), year, sequence);
    }

    // ── Lookups & mapping ────────────────────────────────────────────────────
    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found with email: " + email));
    }

    private Trainee findTrainee(Long traineeID) {
        return traineeRepository.findById(traineeID)
                .orElseThrow(() -> new TraineeNotFoundException("Trainee not found with ID: " + traineeID));
    }

    private TradeCourse findCourse(Long courseID) {
        return courseRepository.findById(courseID)
                .orElseThrow(() -> new CourseNotFoundException("Course not found with ID: " + courseID));
    }

    private TradeCertificate findCertificate(Long certificateID) {
        return certificateRepository.findById(certificateID)
                .orElseThrow(() -> new CertificateNotFoundException(
                        "Certificate not found with ID: " + certificateID));
    }

    private String resolveTraineeName(Long traineeID) {
        return traineeRepository.findById(traineeID).map(Trainee::getName).orElse(null);
    }

    private String resolveCourseName(Long courseID) {
        return courseRepository.findById(courseID).map(TradeCourse::getCourseName).orElse(null);
    }

    private String resolveUserName(Long userID) {
        return userRepository.findById(userID).map(User::getName).orElse(null);
    }

    private void audit(Long userID, String action) {
        auditLogRepository.save(AuditLog.builder()
                .userID(userID).action(action).module(MODULE).build());
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    private CertificateResponseDTO toResponseDTO(TradeCertificate c) {
        return toResponseDTO(c,
                resolveTraineeName(c.getTraineeID()),
                resolveCourseName(c.getCourseID()),
                resolveUserName(c.getIssuedByID()));
    }

    private CertificateResponseDTO toResponseDTO(TradeCertificate c, String traineeName,
                                                 String courseName, String issuedByName) {
        return CertificateResponseDTO.builder()
                .certificateID(c.getCertificateID())
                .traineeID(c.getTraineeID())
                .traineeName(traineeName)
                .courseID(c.getCourseID())
                .courseName(courseName)
                .certificateNumber(c.getCertificateNumber())
                .issuedDate(c.getIssuedDate())
                .qualificationLevel(c.getQualificationLevel())
                .issuedByID(c.getIssuedByID())
                .issuedByName(issuedByName)
                .revocationReason(c.getRevocationReason())
                .status(c.getStatus())
                .build();
    }
}
