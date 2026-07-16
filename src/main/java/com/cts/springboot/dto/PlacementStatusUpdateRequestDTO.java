package com.cts.springboot.dto;

import com.cts.springboot.model.Placement.Status;

import jakarta.validation.constraints.NotNull;

public class PlacementStatusUpdateRequestDTO {

    @NotNull(message = "Status is required")
    private Status status;

    public PlacementStatusUpdateRequestDTO() {}

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
}
