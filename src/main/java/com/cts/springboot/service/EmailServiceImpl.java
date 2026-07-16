package com.cts.springboot.service;

import java.util.logging.Logger;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Sends transactional emails via {@link JavaMailSender} when an SMTP mail sender is
 * configured; otherwise logs the message (so the reset flow works in dev without SMTP).
 */
@Service
public class EmailServiceImpl implements EmailService {

    private static final Logger log = Logger.getLogger(EmailServiceImpl.class.getName());

    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    @Value("${spring.mail.from:no-reply@apprenticetrack.local}")
    private String fromAddress;

    public EmailServiceImpl(ObjectProvider<JavaMailSender> mailSenderProvider) {
        this.mailSenderProvider = mailSenderProvider;
    }

    @Override
    public void sendPasswordResetEmail(String toEmail, String recipientName,
                                       String resetLink, int expiryMinutes) {
        String subject = "ApprenticeTrack — Password Reset Request";
        String body = "Hi " + recipientName + ",\n\n"
                + "We received a request to reset your ApprenticeTrack password.\n"
                + "Reset your password using the link below:\n\n"
                + resetLink + "\n\n"
                + "This link expires in " + expiryMinutes + " minutes.\n\n"
                + "If you didn't request this, please ignore this email.\n\n"
                + "— ApprenticeTrack Team";

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.info("[EMAIL:not-configured] to=" + toEmail + " subject='" + subject
                    + "'\n" + body);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(toEmail);
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
        log.info("Password reset email sent to " + toEmail);
    }
}
