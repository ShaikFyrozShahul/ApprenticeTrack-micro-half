package com.cts.springboot.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class ForgotPasswordRequestDTO {
    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    public ForgotPasswordRequestDTO() {}
    public String getEmail() { return email; }
    public void setEmail(String v) { this.email = v; }
}
