package com.cts.auth.dto;

import com.cts.auth.entity.Role.Status;

import jakarta.validation.constraints.NotNull;

public class RoleStatusUpdateRequestDTO {
    @NotNull(message = "Status is required")
    private Status status;

    public RoleStatusUpdateRequestDTO() {}
    public Status getStatus() { return status; }
    public void setStatus(Status v) { this.status = v; }
}
