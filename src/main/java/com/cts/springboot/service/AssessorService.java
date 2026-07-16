package com.cts.springboot.service;

import java.util.List;

import com.cts.springboot.dto.AssessorAvailabilityDTO;

public interface AssessorService {

    /** Lists active, qualified assessors available for a course, with workload summary. */
    List<AssessorAvailabilityDTO> getAvailableAssessors(Long courseID);
}
