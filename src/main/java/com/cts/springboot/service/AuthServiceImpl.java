package com.cts.springboot.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.LoginRequestDTO;
import com.cts.springboot.dto.LoginResponseDTO;
import com.cts.springboot.dto.RefreshTokenRequestDTO;
import com.cts.springboot.dto.RefreshTokenResponseDTO;
import com.cts.springboot.exception.InvalidCredentialsException;
import com.cts.springboot.exception.InvalidRefreshTokenException;
import com.cts.springboot.exception.UserInactiveException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.RefreshToken;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.RefreshTokenRepository;
import com.cts.springboot.repository.UserRepository;
import com.cts.springboot.security.JwtUtil;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final LoginRateLimiterService rateLimiterService;

    @Value("${jwt.refresh-expiration-seconds:604800}")
    private long refreshExpirationSeconds;

    public AuthServiceImpl(UserRepository userRepository,
                           AuditLogRepository auditLogRepository,
                           RefreshTokenRepository refreshTokenRepository,
                           PasswordEncoder passwordEncoder,
                           JwtUtil jwtUtil,
                           LoginRateLimiterService rateLimiterService) {
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.rateLimiterService = rateLimiterService;
    }

    @Override
    @Transactional
    public LoginResponseDTO login(LoginRequestDTO dto) {

        rateLimiterService.checkRateLimit(dto.getEmail());

        User user = userRepository.findByEmail(dto.getEmail())
                .orElseThrow(() -> {
                    recordFailedAudit(null, dto.getEmail());
                    rateLimiterService.recordFailure(dto.getEmail());
                    return new InvalidCredentialsException("Invalid email or password");
                });

        if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            recordFailedAudit(user.getUserID(), dto.getEmail());
            rateLimiterService.recordFailure(dto.getEmail());
            throw new InvalidCredentialsException("Invalid email or password");
        }

        if (user.getStatus() == User.Status.Inactive) {
            recordFailedAudit(user.getUserID(), dto.getEmail());
            throw new UserInactiveException("Your account is inactive. Please contact the administrator.");
        }

        rateLimiterService.recordSuccess(dto.getEmail());

        String accessToken = jwtUtil.generateAccessToken(user);

        refreshTokenRepository.deleteByUser(user);
        String rawRefreshToken = UUID.randomUUID().toString();
        RefreshToken refreshToken = RefreshToken.builder()
                .token(rawRefreshToken)
                .user(user)
                .expiryDate(Instant.now().plusSeconds(refreshExpirationSeconds))
                .build();
        refreshTokenRepository.save(refreshToken);

        auditLogRepository.save(AuditLog.builder()
                .userID(user.getUserID())
                .action("LoginSuccess")
                .module("Identity")
                .build());

        return LoginResponseDTO.builder()
                .userID(user.getUserID())
                .name(user.getName())
                .role(user.getRole())
                .instituteID(user.getInstituteID())
                .accessToken(accessToken)
                .refreshToken(rawRefreshToken)
                .expiresInSeconds(jwtUtil.getExpirationSeconds())
                .tokenType("Bearer")
                .build();
    }

    @Override
    @Transactional
    public RefreshTokenResponseDTO refreshToken(RefreshTokenRequestDTO dto) {

        RefreshToken stored = refreshTokenRepository.findByToken(dto.getRefreshToken())
                .orElseThrow(() -> new InvalidRefreshTokenException("Invalid or expired refresh token"));

        if (stored.isRevoked() || stored.getExpiryDate().isBefore(Instant.now())) {
            refreshTokenRepository.delete(stored);
            throw new InvalidRefreshTokenException("Refresh token has expired. Please log in again.");
        }

        User user = stored.getUser();
        refreshTokenRepository.delete(stored);

        String newRaw = UUID.randomUUID().toString();
        RefreshToken newToken = RefreshToken.builder()
                .token(newRaw)
                .user(user)
                .expiryDate(Instant.now().plusSeconds(refreshExpirationSeconds))
                .build();
        refreshTokenRepository.save(newToken);

        return RefreshTokenResponseDTO.builder()
                .accessToken(jwtUtil.generateAccessToken(user))
                .refreshToken(newRaw)
                .expiresInSeconds(jwtUtil.getExpirationSeconds())
                .tokenType("Bearer")
                .build();
    }

    private void recordFailedAudit(Long userID, String email) {
        auditLogRepository.save(AuditLog.builder()
                .userID(userID != null ? userID : 0L)
                .action("LoginFailed")
                .module("Identity")
                .build());
    }
}