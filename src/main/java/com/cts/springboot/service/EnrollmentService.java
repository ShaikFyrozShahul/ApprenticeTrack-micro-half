package com.cts.springboot.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.EnrollmentCreateRequestDTO;
import com.cts.springboot.dto.EnrollmentResponseDTO;
import com.cts.springboot.model.CourseEnrollment.Status;

public interface EnrollmentService {

    EnrollmentResponseDTO createEnrollment(EnrollmentCreateRequestDTO dto);

    EnrollmentResponseDTO getEnrollmentById(Long enrollmentID);

    Page<EnrollmentResponseDTO> getAllEnrollments(Long traineeID, Long courseID,
                                                  Long batchID, Status status, Pageable pageable);

    EnrollmentResponseDTO updateStatus(Long enrollmentID, Status newStatus);
}
