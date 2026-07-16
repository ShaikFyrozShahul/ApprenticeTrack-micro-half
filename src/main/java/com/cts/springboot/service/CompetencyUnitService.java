package com.cts.springboot.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.CompetencyUnitCreateRequestDTO;
import com.cts.springboot.dto.CompetencyUnitResponseDTO;
import com.cts.springboot.dto.CompetencyUnitUpdateRequestDTO;
import com.cts.springboot.model.CompetencyUnit.Status;

public interface CompetencyUnitService {

    CompetencyUnitResponseDTO createUnit(CompetencyUnitCreateRequestDTO requestDTO);

    CompetencyUnitResponseDTO getUnitById(Long unitID);

    CompetencyUnitResponseDTO updateUnit(Long unitID, CompetencyUnitUpdateRequestDTO requestDTO);

    void deleteUnit(Long unitID);

    Page<CompetencyUnitResponseDTO> getAllUnits(Long courseID, Status status, Pageable pageable);

    List<CompetencyUnitResponseDTO> getUnitsByCourse(Long courseID);
}
