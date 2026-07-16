package com.cts.springboot.dto;

import com.cts.springboot.model.Employer.Status;

import jakarta.validation.constraints.NotNull;

public class EmployerStatusUpdateRequestDTO {
    @NotNull(message = "Status is required") private Status status;
    public EmployerStatusUpdateRequestDTO() {}
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
}