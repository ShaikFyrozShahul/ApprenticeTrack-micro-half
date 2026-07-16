package com.cts.auth.service;

import com.cts.auth.dto.ResetPasswordRequestDTO;

public interface PasswordResetService {

    /** Always succeeds silently (no email enumeration). Sends a reset link if the email exists. */
    void requestReset(String email);

    /** Validates a token; throws if invalid/expired/used. */
    void validateToken(String token);

    /** Completes the reset: validates token + password, updates hash, invalidates sessions. */
    void resetPassword(ResetPasswordRequestDTO requestDTO);
}
