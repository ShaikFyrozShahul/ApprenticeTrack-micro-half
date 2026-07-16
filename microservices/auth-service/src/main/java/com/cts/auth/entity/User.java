package com.cts.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long userID;

    @NotBlank(message = "Name is required")
    @Column(nullable = false)
    private String name;

    @NotNull(message = "Role is required")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @NotBlank(message = "Phone is required")
    @Pattern(regexp = "^[6-9]\\d{9}$", message = "Phone must be a valid 10-digit Indian mobile number")
    @Column(nullable = false)
    private String phone;

    @NotNull(message = "InstituteID is required")
    @Column(nullable = false)
    private Long instituteID;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.Active;

    /**
     * Access tokens issued before this instant are rejected. Bumped on password reset to
     * invalidate all existing JWT sessions. Null means no cut-off (all tokens accepted).
     */
    @Column(name = "tokens_valid_after")
    private java.time.Instant tokensValidAfter;

    public enum Role {
        Trainee, Employer, Assessor, PlacementOfficer, StipendAdmin, Admin
    }

    public enum Status {
        Active, Inactive, Graduated
    }

    public User() {}

    public User(Long userID, String name, Role role, String email, String password,
                String phone, Long instituteID, Status status) {
        this.userID = userID;
        this.name = name;
        this.role = role;
        this.email = email;
        this.password = password;
        this.phone = phone;
        this.instituteID = instituteID;
        this.status = status;
    }

    // â”€â”€ Getters â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    public Long getUserID() { return userID; }
    public String getName() { return name; }
    public Role getRole() { return role; }
    public String getEmail() { return email; }
    public String getPassword() { return password; }
    public String getPhone() { return phone; }
    public Long getInstituteID() { return instituteID; }
    public Status getStatus() { return status; }
    public java.time.Instant getTokensValidAfter() { return tokensValidAfter; }

    // â”€â”€ Setters â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    public void setUserID(Long userID) { this.userID = userID; }
    public void setName(String name) { this.name = name; }
    public void setRole(Role role) { this.role = role; }
    public void setEmail(String email) { this.email = email; }
    public void setPassword(String password) { this.password = password; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setInstituteID(Long instituteID) { this.instituteID = instituteID; }
    public void setStatus(Status status) { this.status = status; }
    public void setTokensValidAfter(java.time.Instant tokensValidAfter) { this.tokensValidAfter = tokensValidAfter; }

    // â”€â”€ Builder â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private Long userID;
        private String name;
        private Role role;
        private String email;
        private String password;
        private String phone;
        private Long instituteID;
        private Status status = Status.Active;

        public Builder userID(Long userID) { this.userID = userID; return this; }
        public Builder name(String name) { this.name = name; return this; }
        public Builder role(Role role) { this.role = role; return this; }
        public Builder email(String email) { this.email = email; return this; }
        public Builder password(String password) { this.password = password; return this; }
        public Builder phone(String phone) { this.phone = phone; return this; }
        public Builder instituteID(Long instituteID) { this.instituteID = instituteID; return this; }
        public Builder status(Status status) { this.status = status; return this; }

        public User build() {
            User u = new User();
            u.userID = this.userID; u.name = this.name; u.role = this.role;
            u.email = this.email; u.password = this.password; u.phone = this.phone;
            u.instituteID = this.instituteID; u.status = this.status;
            return u;
        }
    }
}