package com.cts.springboot.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.BulkApproveResponseDTO;
import com.cts.springboot.dto.OJTLogResponseDTO;
import com.cts.springboot.exception.InvalidOJTLogStatusException;
import com.cts.springboot.exception.OJTLogNotFoundException;
import com.cts.springboot.exception.UnauthorizedSupervisorException;
import com.cts.springboot.exception.UserNotFoundException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.OJTLog;
import com.cts.springboot.model.OJTLog.Status;
import com.cts.springboot.model.Placement;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.OJTLogRepository;
import com.cts.springboot.repository.PlacementRepository;
import com.cts.springboot.repository.UserRepository;

@Service
public class OJTLogServiceImpl implements OJTLogService {

    private static final String MODULE = "OJTLog";

    private final OJTLogRepository ojtLogRepository;
    private final PlacementRepository placementRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final AuditService auditService;
    private final NotificationDispatcher notificationDispatcher;

    public OJTLogServiceImpl(OJTLogRepository ojtLogRepository,
                             PlacementRepository placementRepository,
                             UserRepository userRepository,
                             AuditLogRepository auditLogRepository,
                             AuditService auditService,
                             NotificationDispatcher notificationDispatcher) {
        this.ojtLogRepository = ojtLogRepository;
        this.placementRepository = placementRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.auditService = auditService;
        this.notificationDispatcher = notificationDispatcher;
    }

    @Override
    @Transactional
    public OJTLogResponseDTO approve(Long logID, String supervisorEmail) {
        User actor = findUser(supervisorEmail);
        OJTLog log = findLog(logID);
        authorizeSupervisor(log, actor);
        doApprove(log, actor);
        return toResponseDTO(log);
    }

    @Override
    @Transactional
    public OJTLogResponseDTO reject(Long logID, String rejectionReason, String supervisorEmail) {
        User actor = findUser(supervisorEmail);
        OJTLog log = findLog(logID);
        authorizeSupervisor(log, actor);
        doReject(log, actor, rejectionReason);
        return toResponseDTO(log);
    }

    @Override
    @Transactional
    public BulkApproveResponseDTO bulkApprove(List<Long> logIDs, String supervisorEmail) {
        User actor = findUser(supervisorEmail);
        BulkApproveResponseDTO result = new BulkApproveResponseDTO();
        result.setTotalRequested(logIDs.size());

        for (Long logID : logIDs) {
            try {
                OJTLog log = findLog(logID);
                authorizeSupervisor(log, actor);
                doApprove(log, actor);
                result.addApproved(logID);
            } catch (RuntimeException ex) {
                result.addFailed(logID, ex.getMessage());
            }
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OJTLogResponseDTO> getLogs(Status status, Long placementID, Pageable pageable) {
        return ojtLogRepository.findAllWithFilters(status, placementID, pageable)
                .map(this::toResponseDTO);
    }

    // ── Core operations ────────────────────────────────────────────────────────
    private void doApprove(OJTLog log, User actor) {
        requireSubmitted(log);
        log.setStatus(Status.SupervisorConfirmed);
        log.setSupervisorConfirmedAt(LocalDateTime.now());
        ojtLogRepository.save(log);

        auditService.record(actor.getUserID(), "OJTLogApproved", MODULE,
                "OJT log confirmed by supervisor. LogID=" + log.getLogID()
                + ", TraineeID=" + log.getTraineeID() + ", PlacementID=" + log.getPlacementID());

        notificationDispatcher.notifyTrainee(log.getTraineeID(),
                "Your OJT log (ID " + log.getLogID() + ") has been confirmed by your supervisor.",
                com.cts.springboot.model.Notification.Category.OJT);
    }

    private void doReject(OJTLog log, User actor, String rejectionReason) {
        requireSubmitted(log);
        log.setStatus(Status.Rejected);
        log.setRejectionReason(rejectionReason);
        ojtLogRepository.save(log);

        auditLogRepository.save(AuditLog.builder()
                .userID(actor.getUserID())
                .action("OJTLogRejected")
                .module(MODULE).build());

        notificationDispatcher.notifyTrainee(log.getTraineeID(),
                "Your OJT log (ID " + log.getLogID() + ") was rejected. Reason: " + rejectionReason,
                com.cts.springboot.model.Notification.Category.OJT);
    }

    // ── Guards ─────────────────────────────────────────────────────────────────
    private void requireSubmitted(OJTLog log) {
        if (log.getStatus() != Status.Submitted) {
            throw new InvalidOJTLogStatusException(
                    "Only logs in 'Submitted' status can be approved/rejected. "
                    + "Current status: " + log.getStatus() + ". LogID: " + log.getLogID());
        }
    }

    /**
     * Authorizes the actor as the placement's supervisor. The only available link
     * between an authenticated user and Placement.SupervisorName is the user's
     * name, so we match on that (case-insensitive).
     */
    private void authorizeSupervisor(OJTLog log, User actor) {
        Placement placement = placementRepository.findById(log.getPlacementID()).orElse(null);
        String supervisorName = placement != null ? placement.getSupervisorName() : null;
        if (supervisorName == null || !supervisorName.trim().equalsIgnoreCase(actor.getName().trim())) {
            throw new UnauthorizedSupervisorException(
                    "User '" + actor.getName() + "' is not the supervisor linked to this placement. LogID: "
                    + log.getLogID());
        }
    }

    // ── Lookups & mapping ────────────────────────────────────────────────────
    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found with email: " + email));
    }

    private OJTLog findLog(Long logID) {
        return ojtLogRepository.findById(logID)
                .orElseThrow(() -> new OJTLogNotFoundException("OJT log not found with ID: " + logID));
    }

    private OJTLogResponseDTO toResponseDTO(OJTLog l) {
        return OJTLogResponseDTO.builder()
                .logID(l.getLogID())
                .placementID(l.getPlacementID())
                .traineeID(l.getTraineeID())
                .logDate(l.getLogDate())
                .tasksPerformed(l.getTasksPerformed())
                .hoursWorked(l.getHoursWorked())
                .traineeSubmittedAt(l.getTraineeSubmittedAt())
                .supervisorConfirmedAt(l.getSupervisorConfirmedAt())
                .rejectionReason(l.getRejectionReason())
                .status(l.getStatus())
                .build();
    }
}
