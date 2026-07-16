package com.cts.auth.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.auth.dto.ResetPasswordRequestDTO;
import com.cts.auth.exception.InvalidResetTokenException;
import com.cts.auth.exception.PasswordMismatchException;
import com.cts.auth.exception.PasswordResetRateLimitException;
import com.cts.auth.exception.ResetTokenAlreadyUsedException;
import com.cts.auth.exception.ResetTokenExpiredException;
import com.cts.auth.exception.WeakPasswordException;
import com.cts.auth.entity.PasswordResetToken;
import com.cts.auth.entity.User;
import com.cts.auth.repository.PasswordResetTokenRepository;
import com.cts.auth.repository.RefreshTokenRepository;
import com.cts.auth.repository.UserRepository;
import com.cts.auth.client.PlatformClient;
import com.cts.auth.client.dto.AuditLogRequest;
import com.cts.auth.client.dto.EmailRequest;

@Service
public class PasswordResetServiceImpl implements PasswordResetService {

    private static final String MODULE = "Identity";
    private static final int MAX_REQUESTS_PER_HOUR = 3;
    /** â‰¥8 chars, â‰¥1 uppercase, â‰¥1 digit, â‰¥1 special char. */
    private static final Pattern STRONG_PASSWORD = Pattern.compile(
            "^(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$");

    private final PasswordResetTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PlatformClient platformClient;
    private final PasswordEncoder passwordEncoder;

    @Value("${password-reset.token-expiry-minutes:30}")
    private int expiryMinutes;

    @Value("${password-reset.link-base-url:http://localhost:2021/api/auth/reset-password}")
    private String resetLinkBaseUrl;

    public PasswordResetServiceImpl(PasswordResetTokenRepository tokenRepository,
                                    UserRepository userRepository,
                                    RefreshTokenRepository refreshTokenRepository,
                                    PlatformClient platformClient,
                                    PasswordEncoder passwordEncoder) {
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.platformClient = platformClient;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void requestReset(String email) {
        Instant hourAgo = Instant.now().minus(1, ChronoUnit.HOURS);
        if (tokenRepository.countByEmailAndCreatedAtAfter(email, hourAgo) >= MAX_REQUESTS_PER_HOUR) {
            throw new PasswordResetRateLimitException("Too many requests");
        }

        // Only issue a token/email if the user exists â€” but the caller always gets the same
        // generic response, so account existence is not revealed.
        userRepository.findByEmail(email).ifPresent(user -> {
            String rawToken = UUID.randomUUID().toString();
            tokenRepository.save(PasswordResetToken.builder()
                    .token(rawToken)
                    .userID(user.getUserID())
                    .email(email)
                    .expiryDate(Instant.now().plus(expiryMinutes, ChronoUnit.MINUTES))
                    .build());

            platformClient.sendPasswordResetEmail(new EmailRequest(email, user.getName(),
                    resetLinkBaseUrl + "?token=" + rawToken, expiryMinutes));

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
        platformClient.recordAudit(new AuditLogRequest(userID, action, MODULE));
    }
}
