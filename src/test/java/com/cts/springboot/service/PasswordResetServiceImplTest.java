package com.cts.springboot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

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

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceImplTest {

    @Mock private PasswordResetTokenRepository tokenRepository;
    @Mock private UserRepository userRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private AuditLogRepository auditLogRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EmailService emailService;

    @InjectMocks private PasswordResetServiceImpl service;

    @BeforeEach
    void setup() {
        ReflectionTestUtils.setField(service, "expiryMinutes", 30);
        ReflectionTestUtils.setField(service, "resetLinkBaseUrl", "http://localhost/reset");
    }

    private User user() {
        return User.builder().userID(1L).name("Alice").email("alice@ex.com").build();
    }

    private PasswordResetToken token(boolean used, Instant expiry) {
        return PasswordResetToken.builder().token("tok").userID(1L).email("alice@ex.com")
                .expiryDate(expiry).used(used).createdAt(Instant.now()).build();
    }

    // ── requestReset ────────────────────────────────────────────────────────

    @Test
    void requestReset_existingUser_createsTokenAndSendsEmail() {
        when(tokenRepository.countByEmailAndCreatedAtAfter(eq("alice@ex.com"), any())).thenReturn(0L);
        when(userRepository.findByEmail("alice@ex.com")).thenReturn(Optional.of(user()));

        service.requestReset("alice@ex.com");

        verify(tokenRepository).save(any(PasswordResetToken.class));
        verify(emailService).sendPasswordResetEmail(eq("alice@ex.com"), eq("Alice"), anyString(), anyInt());
        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    void requestReset_unknownEmail_noTokenButNoError() {
        when(tokenRepository.countByEmailAndCreatedAtAfter(eq("ghost@ex.com"), any())).thenReturn(0L);
        when(userRepository.findByEmail("ghost@ex.com")).thenReturn(Optional.empty());

        service.requestReset("ghost@ex.com");

        verify(tokenRepository, never()).save(any());
        verify(emailService, never()).sendPasswordResetEmail(anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    void requestReset_fourthRequest_throwsRateLimit() {
        when(tokenRepository.countByEmailAndCreatedAtAfter(eq("alice@ex.com"), any())).thenReturn(3L);

        assertThatThrownBy(() -> service.requestReset("alice@ex.com"))
                .isInstanceOf(PasswordResetRateLimitException.class)
                .hasMessage("Too many requests");
        verify(tokenRepository, never()).save(any());
    }

    // ── validateToken ─────────────────────────────────────────────────────────

    @Test
    void validateToken_valid_passes() {
        when(tokenRepository.findByToken("tok"))
                .thenReturn(Optional.of(token(false, Instant.now().plus(10, ChronoUnit.MINUTES))));
        assertThatCode(() -> service.validateToken("tok")).doesNotThrowAnyException();
    }

    @Test
    void validateToken_notFound_throwsInvalid() {
        when(tokenRepository.findByToken("nope")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.validateToken("nope"))
                .isInstanceOf(InvalidResetTokenException.class).hasMessage("Invalid token");
    }

    @Test
    void validateToken_expired_throwsExpired() {
        when(tokenRepository.findByToken("tok"))
                .thenReturn(Optional.of(token(false, Instant.now().minus(1, ChronoUnit.MINUTES))));
        assertThatThrownBy(() -> service.validateToken("tok"))
                .isInstanceOf(ResetTokenExpiredException.class).hasMessage("Token expired");
    }

    // ── resetPassword ─────────────────────────────────────────────────────────

    @Test
    void resetPassword_success_updatesHashAndInvalidatesSessions() {
        PasswordResetToken tok = token(false, Instant.now().plus(10, ChronoUnit.MINUTES));
        when(tokenRepository.findByToken("tok")).thenReturn(Optional.of(tok));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user()));
        when(passwordEncoder.encode("Str0ng@Pass")).thenReturn("HASH");

        ResetPasswordRequestDTO dto = new ResetPasswordRequestDTO();
        dto.setToken("tok");
        dto.setNewPassword("Str0ng@Pass");
        dto.setConfirmPassword("Str0ng@Pass");

        service.resetPassword(dto);

        verify(userRepository).save(org.mockito.ArgumentMatchers.argThat(
                u -> "HASH".equals(u.getPassword()) && u.getTokensValidAfter() != null));
        verify(refreshTokenRepository).deleteByUser(any(User.class));
        assertThat(tok.isUsed()).isTrue();
        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    void resetPassword_alreadyUsedToken_throws() {
        when(tokenRepository.findByToken("tok"))
                .thenReturn(Optional.of(token(true, Instant.now().plus(10, ChronoUnit.MINUTES))));

        ResetPasswordRequestDTO dto = new ResetPasswordRequestDTO();
        dto.setToken("tok");
        dto.setNewPassword("Str0ng@Pass");
        dto.setConfirmPassword("Str0ng@Pass");

        assertThatThrownBy(() -> service.resetPassword(dto))
                .isInstanceOf(ResetTokenAlreadyUsedException.class).hasMessage("Token already used");
    }

    @Test
    void resetPassword_mismatch_throws() {
        when(tokenRepository.findByToken("tok"))
                .thenReturn(Optional.of(token(false, Instant.now().plus(10, ChronoUnit.MINUTES))));

        ResetPasswordRequestDTO dto = new ResetPasswordRequestDTO();
        dto.setToken("tok");
        dto.setNewPassword("Str0ng@Pass");
        dto.setConfirmPassword("Different1@");

        assertThatThrownBy(() -> service.resetPassword(dto))
                .isInstanceOf(PasswordMismatchException.class);
    }

    @Test
    void resetPassword_weakPassword_throws() {
        when(tokenRepository.findByToken("tok"))
                .thenReturn(Optional.of(token(false, Instant.now().plus(10, ChronoUnit.MINUTES))));

        ResetPasswordRequestDTO dto = new ResetPasswordRequestDTO();
        dto.setToken("tok");
        dto.setNewPassword("weak");            // too short, no uppercase/digit/special
        dto.setConfirmPassword("weak");

        assertThatThrownBy(() -> service.resetPassword(dto))
                .isInstanceOf(WeakPasswordException.class);
        verify(userRepository, never()).save(any());
    }
}
