package com.cts.springboot.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.PlacementCreateRequestDTO;
import com.cts.springboot.dto.PlacementResponseDTO;
import com.cts.springboot.model.Placement.Status;

public interface PlacementService {

    PlacementResponseDTO createPlacement(PlacementCreateRequestDTO dto);

    PlacementResponseDTO getPlacementById(Long placementID);

    Page<PlacementResponseDTO> getAllPlacements(Long traineeID, Long employerID,
                                                Long vacancyID, Status status, Pageable pageable);

    PlacementResponseDTO updateStatus(Long placementID, Status newStatus);
}
