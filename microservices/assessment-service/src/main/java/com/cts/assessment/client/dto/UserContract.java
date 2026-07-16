package com.cts.assessment.client.dto;

/**
 * Lightweight view of an auth-service {@code User}. Role and status are carried as
 * strings so assessment-service does not depend on the auth-owned enums; the assessor
 * checks compare against the literal {@code "Assessor"} / {@code "Active"} values.
 */
public class UserContract {

    private Long userID;
    private String name;
    private String email;
    private String role;
    private String status;

    public UserContract() {}

    public Long getUserID() { return userID; }
    public void setUserID(Long userID) { this.userID = userID; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}