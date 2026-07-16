package com.cts.springboot.service;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.BatchCreateRequestDTO;
import com.cts.springboot.dto.BatchResponseDTO;
import com.cts.springboot.dto.BatchStatusUpdateRequestDTO;
import com.cts.springboot.dto.BatchUpdateRequestDTO;
import com.cts.springboot.exception.BatchHasEnrolledTraineesException;
import com.cts.springboot.exception.BatchNotFoundException;
import com.cts.springboot.exception.CourseNotFoundException;
import com.cts.springboot.exception.DuplicateBatchCodeException;
import com.cts.springboot.exception.InvalidStatusTransitionException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.TrainingBatch;
import com.cts.springboot.model.TrainingBatch.Status;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.CourseEnrollmentRepository;
import com.cts.springboot.repository.TradeCourseRepository;
import com.cts.springboot.repository.TrainingBatchRepository;

@Service
public class BatchServiceImpl implements BatchService {

    private final TrainingBatchRepository batchRepository;
    private final TradeCourseRepository tradeCourseRepository;
    private final CourseEnrollmentRepository enrollmentRepository;
    private final AuditLogRepository auditLogRepository;

    public BatchServiceImpl(TrainingBatchRepository batchRepository,
                             TradeCourseRepository tradeCourseRepository,
                             CourseEnrollmentRepository enrollmentRepository,
                             AuditLogRepository auditLogRepository) {
        this.batchRepository = batchRepository;
        this.tradeCourseRepository = tradeCourseRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional
    public BatchResponseDTO createBatch(BatchCreateRequestDTO dto) {
        if (!tradeCourseRepository.existsById(dto.getCourseID())) {
			throw new CourseNotFoundException("Course not found with ID: " + dto.getCourseID());
		}
        if (batchRepository.existsByCourseIDAndBatchCode(dto.getCourseID(), dto.getBatchCode())) {
			throw new DuplicateBatchCodeException("BatchCode '" + dto.getBatchCode() +
                    "' already exists for CourseID: " + dto.getCourseID());
		}
        TrainingBatch batch = TrainingBatch.builder()
                .courseID(dto.getCourseID()).batchCode(dto.getBatchCode())
                .startDate(dto.getStartDate()).endDate(dto.getEndDate())
                .trainerID(dto.getTrainerID()).venueID(dto.getVenueID())
                .capacity(dto.getCapacity()).status(Status.Upcoming).build();
        TrainingBatch saved = batchRepository.save(batch);
        auditLogRepository.save(AuditLog.builder()
                .userID(0L).action("BatchCreated: " + saved.getBatchCode())
                .module("BatchManagement").build());
        return toResponseDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public BatchResponseDTO getBatchById(Long batchID) {
        return toResponseDTO(findBatch(batchID));
    }

    @Override
    @Transactional
    public BatchResponseDTO updateBatch(Long batchID, BatchUpdateRequestDTO dto) {
        TrainingBatch batch = findBatch(batchID);
        if (batch.getStatus() == Status.Completed) {
			throw new InvalidStatusTransitionException("Completed batches cannot be updated.");
		}
        batch.setTrainerID(dto.getTrainerID());
        batch.setVenueID(dto.getVenueID());
        batch.setCapacity(dto.getCapacity());
        batch.setStartDate(dto.getStartDate());
        batch.setEndDate(dto.getEndDate());
        TrainingBatch updated = batchRepository.save(batch);
        auditLogRepository.save(AuditLog.builder()
                .userID(0L).action("BatchUpdated: " + updated.getBatchCode())
                .module("BatchManagement").build());
        return toResponseDTO(updated);
    }

    @Override
    @Transactional
    public BatchResponseDTO updateStatus(Long batchID, BatchStatusUpdateRequestDTO dto) {
        TrainingBatch batch = findBatch(batchID);
        Status current = batch.getStatus();
        Status target = dto.getStatus();
        validateStatusTransition(current, target);
        batch.setStatus(target);
        TrainingBatch updated = batchRepository.save(batch);
        auditLogRepository.save(AuditLog.builder()
                .userID(0L)
                .action("BatchStatusChanged: " + current + " -> " + target + " [" + updated.getBatchCode() + "]")
                .module("BatchManagement").build());
        return toResponseDTO(updated);
    }

    @Override
    @Transactional
    public void deleteBatch(Long batchID) {
        TrainingBatch batch = findBatch(batchID);
        if (enrollmentRepository.existsByBatchID(batchID)) {
			throw new BatchHasEnrolledTraineesException("Batch '" + batch.getBatchCode() +
                    "' cannot be deleted — trainees are enrolled.");
		}
        batchRepository.delete(batch);
        auditLogRepository.save(AuditLog.builder()
                .userID(0L).action("BatchDeleted: " + batch.getBatchCode())
                .module("BatchManagement").build());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BatchResponseDTO> getAllBatches(Long courseID, Status status,
                                                LocalDate fromDate, LocalDate toDate,
                                                Pageable pageable) {
        return batchRepository.findAllWithFilters(courseID, status, fromDate, toDate, pageable)
                .map(this::toResponseDTO);
    }

    private TrainingBatch findBatch(Long batchID) {
        return batchRepository.findById(batchID)
                .orElseThrow(() -> new BatchNotFoundException("Batch not found with ID: " + batchID));
    }

    private void validateStatusTransition(Status current, Status target) {
        if (current == target) {
			throw new InvalidStatusTransitionException("Batch is already in '" + current + "' status.");
		}
        boolean valid = (current == Status.Upcoming && target == Status.Active)
                     || (current == Status.Active && target == Status.Completed);
        if (!valid) {
			throw new InvalidStatusTransitionException(
                    "Invalid transition: " + current + " -> " + target +
                    ". Allowed: Upcoming -> Active -> Completed only.");
		}
    }

    private BatchResponseDTO toResponseDTO(TrainingBatch b) {
        long enrolledCount = enrollmentRepository.countByBatchID(b.getBatchID());
        return BatchResponseDTO.builder()
                .batchID(b.getBatchID()).courseID(b.getCourseID()).batchCode(b.getBatchCode())
                .startDate(b.getStartDate()).endDate(b.getEndDate())
                .trainerID(b.getTrainerID()).venueID(b.getVenueID())
                .capacity(b.getCapacity()).status(b.getStatus())
                .enrolledTraineeCount(enrolledCount).build();
    }
}