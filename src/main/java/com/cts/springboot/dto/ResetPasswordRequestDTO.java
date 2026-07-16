package com.cts.springboot.dto;

import jakarta.validation.constraints.NotBlank;

public class ResetPasswordRequestDTO {
    @NotBlank(message = "Token is required") private String token;
    @NotBlank(message = "New password is required") private String newPassword;
    @NotBlank(message = "Password confirmation is required") private String confirmPassword;

    public ResetPasswordRequestDTO() {}
    public String getToken() { return token; }
    public String getNewPassword() { return newPassword; }
    public String getConfirmPassword() { return confirmPassword; }
    public void setToken(String v) { this.token = v; }
    public void setNewPassword(String v) { this.newPassword = v; }
    public void setConfirmPassword(String v) { this.confirmPassword = v; }
}
