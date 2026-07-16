package com.cts.springboot.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.ResetPasswordRequestDTO;
import com.cts.springboot.exception.InvalidResetTokenException;
import com.cts.springboot.exception.PasswordMismatchException;
import com.cts.springboot.exception.PasswordResetRateLimitException;
import com.cts.springboot.exception.ResetTokenAlreadyUsedException;
import com.cts.springboot.exception.ResetTokenExpiredException;
import com.cts.springboot.exception.WeakPasswordException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.PasswordResetToken;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.PasswordResetTokenRepository;
import com.cts.springboot.repository.RefreshTokenRepository;
import com.cts.springboot.repository.UserRepository;

@Service
public class PasswordResetServiceImpl implements PasswordResetService {

    private static final String MODULE = "Identity";
    private static final int MAX_REQUESTS_PER_HOUR = 3;
    /** ≥8 chars, ≥1 uppercase, ≥1 digit, ≥1 special char. */
    private static final Pattern STRONG_PASSWORD = Pattern.compile(
            "^(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$");

    private final PasswordResetTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    @Value("${password-reset.token-expiry-minutes:30}")
    private int expiryMinutes;

    @Value("${password-reset.link-base-url:http://localhost:2021/api/auth/reset-password}")
    private String resetLinkBaseUrl;

    public PasswordResetServiceImpl(PasswordResetTokenRepository tokenRepository,
                                    UserRepository userRepository,
                                    RefreshTokenRepository refreshTokenRepository,
                                    AuditLogRepository auditLogRepository,
                                    PasswordEncoder passwordEncoder,
                                    EmailService emailService) {
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    @Override
    @Transactional
    public void requestReset(String email) {
        Instant hourAgo = Instant.now().minus(1, ChronoUnit.HOURS);
        if (tokenRepository.countByEmailAndCreatedAtAfter(email, hourAgo) >= MAX_REQUESTS_PER_HOUR) {
            throw new PasswordResetRateLimitException("Too many requests");
        }

        // Only issue a token/email if the user exists — but the caller always gets the same
        // generic response, so account existence is not revealed.
        userRepository.findByEmail(email).ifPresent(user -> {
            String rawToken = UUID.randomUUID().toString();
            tokenRepository.save(PasswordResetToken.builder()
                    .token(rawToken)
                    .userID(user.getUserID())
                    .email(email)
                    .expiryDate(Instant.now().plus(expiryMinutes, ChronoUnit.MINUTES))
                    .build());

            emailService.sendPasswordResetEmail(email, user.getName(),
                    resetLinkBaseUrl + "?token=" + rawToken, expiryMinutes);

            audit(user.getUserID(), "PasswordResetRequested");
        });
    }

    @Override
    @Transactional(readOnly = true)
    public void validateToken(String token) {
        PasswordResetToken t = tokenRepository.findByToken(token)
                .orElseThrow(() -> new InvalidResetTokenException("Invalid token"));
        if (t.isExpired()) {
            throw new ResetTokenExpiredException("Token expired");
        }
        if (t.isUsed()) {
            throw new InvalidResetTokenException("Invalid token");
        }
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequestDTO dto) {
        PasswordResetToken t = tokenRepository.findByToken(dto.getToken())
                .orElseThrow(() -> new InvalidResetTokenException("Invalid token"));
        if (t.isUsed()) {
            throw new ResetTokenAlreadyUsedException("Token already used");
        }
        if (t.isExpired()) {
            throw new ResetTokenExpiredException("Token expired");
        }
        if (!dto.getNewPassword().equals(dto.getConfirmPassword())) {
            throw new PasswordMismatchException("Passwords do not match");
        }
        if (!STRONG_PASSWORD.matcher(dto.getNewPassword()).matches()) {
            throw new WeakPasswordException(
                    "Password must be at least 8 characters and include an uppercase letter, "
                    + "a number, and a special character.");
        }

        User user = userRepository.findById(t.getUserID())
                .orElseThrow(() -> new InvalidResetTokenException("Invalid token"));

        user.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        // Invalidate all existing JWT sessions and refresh tokens.
        user.setTokensValidAfter(Instant.now());
        userRepository.save(user);
        refreshTokenRepository.deleteByUser(user);

        t.setUsed(true);
        tokenRepository.save(t);

        audit(user.getUserID(), "PasswordResetCompleted");
    }

    private void audit(Long userID, String action) {
        auditLogRepository.save(AuditLog.builder()
                .userID(userID).action(action).module(MODULE).build());
    }
}
