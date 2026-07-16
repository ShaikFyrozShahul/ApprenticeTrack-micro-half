package com.cts.auth.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.auth.dto.UserRegistrationRequestDTO;
import com.cts.auth.dto.UserRegistrationResponseDTO;
import com.cts.auth.exception.DuplicateEmailException;
import com.cts.auth.entity.User;
import com.cts.auth.repository.UserRepository;
import com.cts.auth.client.PlatformClient;
import com.cts.auth.client.dto.AuditLogRequest;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PlatformClient platformClient;
    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(UserRepository userRepository,
                           PlatformClient platformClient,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.platformClient = platformClient;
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

        platformClient.recordAudit(new AuditLogRequest(saved.getUserID(), "UserRegistered", "Identity"));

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