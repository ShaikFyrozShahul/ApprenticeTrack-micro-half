package com.cts.springboot.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.AssessorAvailabilityDTO;
import com.cts.springboot.exception.CourseNotFoundException;
import com.cts.springboot.model.TradeTest;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.TradeCourseRepository;
import com.cts.springboot.repository.TradeTestRepository;
import com.cts.springboot.repository.UserRepository;

@Service
public class AssessorServiceImpl implements AssessorService {

    private final UserRepository userRepository;
    private final TradeCourseRepository courseRepository;
    private final TradeTestRepository tradeTestRepository;

    public AssessorServiceImpl(UserRepository userRepository,
                               TradeCourseRepository courseRepository,
                               TradeTestRepository tradeTestRepository) {
        this.userRepository = userRepository;
        this.courseRepository = courseRepository;
        this.tradeTestRepository = tradeTestRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssessorAvailabilityDTO> getAvailableAssessors(Long courseID) {
        if (!courseRepository.existsById(courseID)) {
            throw new CourseNotFoundException("Trade course not found with ID: " + courseID);
        }
        // Qualification is modelled as an active Assessor. (There is no course-specific
        // assessor-qualification mapping in the domain; all active assessors qualify.)
        return userRepository.findByRoleAndStatus(User.Role.Assessor, User.Status.Active).stream()
                .map(this::toAvailabilityDTO)
                .collect(Collectors.toList());
    }

    private AssessorAvailabilityDTO toAvailabilityDTO(User assessor) {
        long workload = tradeTestRepository.countByAssessorIDAndStatus(
                assessor.getUserID(), TradeTest.Status.Scheduled);
        return AssessorAvailabilityDTO.builder()
                .assessorID(assessor.getUserID())
                .name(assessor.getName())
                .email(assessor.getEmail())
                .status(assessor.getStatus())
                .scheduledTestCount(workload)
                .build();
    }
}
