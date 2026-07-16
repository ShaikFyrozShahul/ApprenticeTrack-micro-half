package com.cts.springboot.dto;

import com.cts.springboot.model.TrainingBatch.Status;

import jakarta.validation.constraints.NotNull;

public class BatchStatusUpdateRequestDTO {
    @NotNull(message = "Status is required") private Status status;
    public BatchStatusUpdateRequestDTO() {}
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
}