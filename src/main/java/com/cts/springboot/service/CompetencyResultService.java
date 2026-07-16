package com.cts.springboot.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.BulkCompetencyResultResponseDTO;
import com.cts.springboot.dto.CompetencyResultCreateRequestDTO;
import com.cts.springboot.dto.CompetencyResultResponseDTO;
import com.cts.springboot.model.CompetencyResult.Outcome;

public interface CompetencyResultService {

    CompetencyResultResponseDTO createResult(CompetencyResultCreateRequestDTO dto, String assessorEmail);

    BulkCompetencyResultResponseDTO bulkCreate(List<CompetencyResultCreateRequestDTO> results, String assessorEmail);

    Page<CompetencyResultResponseDTO> getResults(Long testID, Long traineeID, Long unitID,
                                                 Outcome outcome, Pageable pageable);
}
