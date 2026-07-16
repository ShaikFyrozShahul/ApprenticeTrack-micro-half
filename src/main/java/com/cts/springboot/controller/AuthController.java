package com.cts.springboot.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.cts.springboot.dto.ForgotPasswordRequestDTO;
import com.cts.springboot.dto.LoginRequestDTO;
import com.cts.springboot.dto.LoginResponseDTO;
import com.cts.springboot.dto.MessageResponseDTO;
import com.cts.springboot.dto.RefreshTokenRequestDTO;
import com.cts.springboot.dto.RefreshTokenResponseDTO;
import com.cts.springboot.dto.ResetPasswordRequestDTO;
import com.cts.springboot.service.AuthService;
import com.cts.springboot.service.PasswordResetService;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
@SecurityRequirement(name = "bearerAuth")
public class AuthController {

    private final AuthService authService;
    private final PasswordResetService passwordResetService;

    public AuthController(AuthService authService, PasswordResetService passwordResetService) {
        this.authService = authService;
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponseDTO> login(
            @Valid @RequestBody LoginRequestDTO requestDTO) {
        return ResponseEntity.ok(authService.login(requestDTO));
    }

    @PostMapping("/refresh")
    public ResponseEntity<RefreshTokenResponseDTO> refresh(
            @Valid @RequestBody RefreshTokenRequestDTO requestDTO) {
        return ResponseEntity.ok(authService.refreshToken(requestDTO));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<MessageResponseDTO> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequestDTO requestDTO) {
        passwordResetService.requestReset(requestDTO.getEmail());
        return ResponseEntity.ok(
                new MessageResponseDTO("If the email exists, a reset link has been sent"));
    }

    @GetMapping("/reset-password")
    public ResponseEntity<MessageResponseDTO> validateResetToken(@RequestParam String token) {
        passwordResetService.validateToken(token);
        return ResponseEntity.ok(new MessageResponseDTO("Token is valid"));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<MessageResponseDTO> resetPassword(
            @Valid @RequestBody ResetPasswordRequestDTO requestDTO) {
        passwordResetService.resetPassword(requestDTO);
        return ResponseEntity.ok(new MessageResponseDTO("Password reset successfully"));
    }
}