package com.cts.springboot.dto;

import com.cts.springboot.model.CourseEnrollment.Status;

import jakarta.validation.constraints.NotNull;

public class EnrollmentStatusUpdateRequestDTO {

    @NotNull(message = "Status is required")
    private Status status;

    public EnrollmentStatusUpdateRequestDTO() {}

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
}
