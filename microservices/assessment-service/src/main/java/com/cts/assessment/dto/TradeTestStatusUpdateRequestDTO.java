package com.cts.assessment.dto;

import com.cts.assessment.entity.TradeTest.Status;

import jakarta.validation.constraints.NotNull;

public class TradeTestStatusUpdateRequestDTO {

    @NotNull(message = "Status is required")
    private Status status;

    public TradeTestStatusUpdateRequestDTO() {}

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
}
