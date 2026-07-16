package com.cts.springboot.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.TradeCourseCreateRequestDTO;
import com.cts.springboot.dto.TradeCourseResponseDTO;
import com.cts.springboot.dto.TradeCourseUpdateRequestDTO;
import com.cts.springboot.model.TradeCourse.QualificationLevel;
import com.cts.springboot.model.TradeCourse.Status;

public interface TradeCourseService {

    TradeCourseResponseDTO createCourse(TradeCourseCreateRequestDTO requestDTO);

    TradeCourseResponseDTO getCourseById(Long courseID);

    TradeCourseResponseDTO updateCourse(Long courseID, TradeCourseUpdateRequestDTO requestDTO);

    void deleteCourse(Long courseID);

    Page<TradeCourseResponseDTO> getAllCourses(String sector, QualificationLevel qualificationLevel,
                                               Status status, Pageable pageable);
}
