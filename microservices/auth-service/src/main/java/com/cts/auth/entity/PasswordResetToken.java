package com.cts.auth.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Single-use, time-limited password reset token sent to a user via email.
 */
@Entity
@Table(name = "password_reset_tokens")
public class PasswordResetToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String token;

    @Column(nullable = false)
    private Long userID;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private Instant expiryDate;

    @Column(nullable = false)
    private boolean used = false;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public PasswordResetToken() {}

    public boolean isExpired() { return Instant.now().isAfter(expiryDate); }

    // â”€â”€ Getters â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    public Long getId() { return id; }
    public String getToken() { return token; }
    public Long getUserID() { return userID; }
    public String getEmail() { return email; }
    public Instant getExpiryDate() { return expiryDate; }
    public boolean isUsed() { return used; }
    public Instant getCreatedAt() { return createdAt; }

    // â”€â”€ Setters â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    public void setId(Long id) { this.id = id; }
    public void setToken(String token) { this.token = token; }
    public void setUserID(Long userID) { this.userID = userID; }
    public void setEmail(String email) { this.email = email; }
    public void setExpiryDate(Instant expiryDate) { this.expiryDate = expiryDate; }
    public void setUsed(boolean used) { this.used = used; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    // â”€â”€ Builder â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private String token;
        private Long userID;
        private String email;
        private Instant expiryDate;
        private boolean used = false;
        private Instant createdAt = Instant.now();

        public Builder token(String v) { this.token = v; return this; }
        public Builder userID(Long v) { this.userID = v; return this; }
        public Builder email(String v) { this.email = v; return this; }
        public Builder expiryDate(Instant v) { this.expiryDate = v; return this; }
        public Builder used(boolean v) { this.used = v; return this; }
        public Builder createdAt(Instant v) { this.createdAt = v; return this; }

        public PasswordResetToken build() {
            PasswordResetToken t = new PasswordResetToken();
            t.token = this.token; t.userID = this.userID; t.email = this.email;
            t.expiryDate = this.expiryDate; t.used = this.used; t.createdAt = this.createdAt;
            return t;
        }
    }
}
