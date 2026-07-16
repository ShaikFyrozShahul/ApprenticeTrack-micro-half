package com.cts.auth.client.dto;

/**
 * Password-reset email request sent to platform-service, which owns email
 * dispatch (see MIGRATION_PLAN.md §3).
 */
public class EmailRequest {

    private String toEmail;
    private String recipientName;
    private String resetLink;
    private int expiryMinutes;

    public EmailRequest() {}

    public EmailRequest(String toEmail, String recipientName, String resetLink, int expiryMinutes) {
        this.toEmail = toEmail;
        this.recipientName = recipientName;
        this.resetLink = resetLink;
        this.expiryMinutes = expiryMinutes;
    }

    public String getToEmail() { return toEmail; }
    public void setToEmail(String toEmail) { this.toEmail = toEmail; }

    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }

    public String getResetLink() { return resetLink; }
    public void setResetLink(String resetLink) { this.resetLink = resetLink; }

    public int getExpiryMinutes() { return expiryMinutes; }
    public void setExpiryMinutes(int expiryMinutes) { this.expiryMinutes = expiryMinutes; }
}