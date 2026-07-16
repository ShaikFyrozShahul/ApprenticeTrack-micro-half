package com.cts.springboot.service;

import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.RoleAssignmentRequestDTO;
import com.cts.springboot.dto.RoleCreateRequestDTO;
import com.cts.springboot.dto.RoleResponseDTO;
import com.cts.springboot.dto.RoleStatusUpdateRequestDTO;
import com.cts.springboot.dto.RoleUpdateRequestDTO;
import com.cts.springboot.dto.UserRolesResponseDTO;
import com.cts.springboot.model.Role.Status;

public interface RoleService {

    // ── CRUD ────────────────────────────────────────────────────────────────
    RoleResponseDTO createRole(RoleCreateRequestDTO requestDTO);

    RoleResponseDTO getRoleById(Long roleID);

    RoleResponseDTO updateRole(Long roleID, RoleUpdateRequestDTO requestDTO);

    RoleResponseDTO updateStatus(Long roleID, RoleStatusUpdateRequestDTO requestDTO);

    void deleteRole(Long roleID);

    Page<RoleResponseDTO> getAllRoles(Status status, String roleName, Pageable pageable);

    // ── Assignment ──────────────────────────────────────────────────────────
    UserRolesResponseDTO assignRole(RoleAssignmentRequestDTO requestDTO);

    void revokeRole(RoleAssignmentRequestDTO requestDTO);

    UserRolesResponseDTO getUserRoles(Long userID);

    // ── Permission enforcement ────────────────────────────────────────────────
    Set<String> getEffectivePermissions(Long userID);

    boolean hasPermission(Long userID, String permission);

    void checkPermission(Long userID, String permission);
}
