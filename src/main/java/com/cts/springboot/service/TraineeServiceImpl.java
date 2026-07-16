package com.cts.springboot.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.TraineeCreateRequestDTO;
import com.cts.springboot.dto.TraineeResponseDTO;
import com.cts.springboot.dto.TraineeUpdateRequestDTO;
import com.cts.springboot.exception.TraineeNotFoundException;
import com.cts.springboot.exception.UserNotFoundException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.Trainee;
import com.cts.springboot.model.Trainee.EmergencyContact;
import com.cts.springboot.model.Trainee.Status;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.TraineeRepository;
import com.cts.springboot.repository.UserRepository;

@Service
public class TraineeServiceImpl implements TraineeService {

    private final TraineeRepository traineeRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;

    public TraineeServiceImpl(TraineeRepository traineeRepository,
                               UserRepository userRepository,
                               AuditLogRepository auditLogRepository) {
        this.traineeRepository = traineeRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional
    public TraineeResponseDTO createTrainee(TraineeCreateRequestDTO dto) {
        if (!userRepository.existsById(dto.getUserID())) {
            throw new UserNotFoundException("User not found with ID: " + dto.getUserID());
        }
        Trainee trainee = Trainee.builder()
                .userID(dto.getUserID()).name(dto.getName())
                .dateOfBirth(dto.getDateOfBirth()).gender(dto.getGender())
                .educationLevel(dto.getEducationLevel()).address(dto.getAddress())
                .phone(dto.getPhone())
                .emergencyContact(new EmergencyContact(
                        dto.getEmergencyContact().getName(),
                        dto.getEmergencyContact().getPhone()))
                .status(Status.Active).build();
        Trainee saved = traineeRepository.save(trainee);
        auditLogRepository.save(AuditLog.builder()
                .userID(dto.getUserID()).action("TraineeCreated").module("TraineeProfile").build());
        return toResponseDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public TraineeResponseDTO getTraineeById(Long traineeID) {
        return toResponseDTO(findTrainee(traineeID));
    }

    @Override
    @Transactional
    public TraineeResponseDTO updateTrainee(Long traineeID, TraineeUpdateRequestDTO dto) {
        Trainee trainee = findTrainee(traineeID);
        trainee.setName(dto.getName());
        trainee.setAddress(dto.getAddress());
        trainee.setPhone(dto.getPhone());
        trainee.setEducationLevel(dto.getEducationLevel());
        trainee.setEmergencyContact(new EmergencyContact(
                dto.getEmergencyContact().getName(),
                dto.getEmergencyContact().getPhone()));
        Trainee updated = traineeRepository.save(trainee);
        auditLogRepository.save(AuditLog.builder()
                .userID(updated.getUserID()).action("TraineeUpdated").module("TraineeProfile").build());
        return toResponseDTO(updated);
    }

    @Override
    @Transactional
    public void deleteTrainee(Long traineeID) {
        Trainee trainee = findTrainee(traineeID);
        trainee.setStatus(Status.Dropout);
        traineeRepository.save(trainee);
        auditLogRepository.save(AuditLog.builder()
                .userID(trainee.getUserID()).action("TraineeDeleted").module("TraineeProfile").build());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TraineeResponseDTO> getAllTrainees(Status status, String name, Pageable pageable) {
        return traineeRepository.findAllWithFilters(status, name, pageable).map(this::toResponseDTO);
    }

    private Trainee findTrainee(Long traineeID) {
        return traineeRepository.findById(traineeID)
                .orElseThrow(() -> new TraineeNotFoundException("Trainee not found with ID: " + traineeID));
    }

    private TraineeResponseDTO toResponseDTO(Trainee t) {
        return TraineeResponseDTO.builder()
                .traineeID(t.getTraineeID()).userID(t.getUserID()).name(t.getName())
                .dateOfBirth(t.getDateOfBirth()).gender(t.getGender())
                .educationLevel(t.getEducationLevel()).address(t.getAddress())
                .phone(t.getPhone())
                .emergencyContact(TraineeResponseDTO.EmergencyContactDTO.builder()
                        .name(t.getEmergencyContact().getName())
                        .phone(t.getEmergencyContact().getPhone()).build())
                .status(t.getStatus()).build();
    }
}