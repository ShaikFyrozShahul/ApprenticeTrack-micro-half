package com.cts.springboot.service;

import com.cts.springboot.dto.DashboardResponseDTO;

public interface DashboardService {

    /**
     * Build the role-specific dashboard for the authenticated user.
     *
     * @param email      authenticated user's email (JWT subject)
     * @param employerID optional employer scope, only honoured for the Employer
     *                   role (the Employer entity is not yet linked to User)
     */
    DashboardResponseDTO getDashboard(String email, Long employerID);
}
