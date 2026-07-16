package com.cts.springboot.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.TraineeCreateRequestDTO;
import com.cts.springboot.dto.TraineeResponseDTO;
import com.cts.springboot.dto.TraineeUpdateRequestDTO;
import com.cts.springboot.model.Trainee.Status;

public interface TraineeService {

    TraineeResponseDTO createTrainee(TraineeCreateRequestDTO requestDTO);

    TraineeResponseDTO getTraineeById(Long traineeID);

    TraineeResponseDTO updateTrainee(Long traineeID, TraineeUpdateRequestDTO requestDTO);

    void deleteTrainee(Long traineeID); // soft-delete → Status = Dropout

    Page<TraineeResponseDTO> getAllTrainees(Status status, String name, Pageable pageable);
}
