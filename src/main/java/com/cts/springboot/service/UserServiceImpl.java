package com.cts.springboot.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.UserRegistrationRequestDTO;
import com.cts.springboot.dto.UserRegistrationResponseDTO;
import com.cts.springboot.exception.DuplicateEmailException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.UserRepository;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(UserRepository userRepository,
                           AuditLogRepository auditLogRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public UserRegistrationResponseDTO registerUser(UserRegistrationRequestDTO dto) {

        // Check email uniqueness
        if (userRepository.existsByEmail(dto.getEmail())) {
            throw new DuplicateEmailException("Email already registered: " + dto.getEmail());
        }

        // Build user with BCrypt-encoded password
        User user = User.builder()
                .name(dto.getName())
                .role(dto.getRole())
                .email(dto.getEmail())
                .password(passwordEncoder.encode(dto.getPassword()))
                .phone(dto.getPhone())
                .instituteID(dto.getInstituteID())
                .status(User.Status.Active)
                .build();

        User saved = userRepository.save(user);

        auditLogRepository.save(AuditLog.builder()
                .userID(saved.getUserID())
                .action("UserRegistered")
                .module("Identity")
                .build());

        return UserRegistrationResponseDTO.builder()
                .userID(saved.getUserID())
                .name(saved.getName())
                .role(saved.getRole())
                .email(saved.getEmail())
                .phone(saved.getPhone())
                .instituteID(saved.getInstituteID())
                .status(saved.getStatus())
                .build();
    }
}