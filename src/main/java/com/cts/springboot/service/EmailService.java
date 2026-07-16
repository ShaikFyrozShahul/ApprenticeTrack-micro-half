package com.cts.springboot.service;

public interface EmailService {

    /** Sends the password-reset email to the given recipient. */
    void sendPasswordResetEmail(String toEmail, String recipientName, String resetLink, int expiryMinutes);
}
