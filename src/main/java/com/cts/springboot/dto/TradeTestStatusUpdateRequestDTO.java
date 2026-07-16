package com.cts.springboot.dto;

import com.cts.springboot.model.TradeTest.Status;

import jakarta.validation.constraints.NotNull;

public class TradeTestStatusUpdateRequestDTO {

    @NotNull(message = "Status is required")
    private Status status;

    public TradeTestStatusUpdateRequestDTO() {}

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
}
