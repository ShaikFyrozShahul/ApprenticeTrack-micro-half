package com.cts.springboot.service;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.VacancyCreateRequestDTO;
import com.cts.springboot.dto.VacancyResponseDTO;
import com.cts.springboot.dto.VacancyUpdateRequestDTO;
import com.cts.springboot.model.ApprenticeshipVacancy.Status;

public interface VacancyService {

    VacancyResponseDTO createVacancy(VacancyCreateRequestDTO requestDTO);

    VacancyResponseDTO getVacancyById(Long vacancyID);

    VacancyResponseDTO updateVacancy(Long vacancyID, VacancyUpdateRequestDTO requestDTO);

    Page<VacancyResponseDTO> getAllVacancies(Long employerID, String tradeRequired,
                                             Status status, LocalDate fromDate,
                                             LocalDate toDate, Pageable pageable);

    int expireOldVacancies(); // manual trigger — returns count of expired vacancies
}
