package com.cts.springboot.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.RoleAssignmentRequestDTO;
import com.cts.springboot.dto.RoleCreateRequestDTO;
import com.cts.springboot.dto.RoleResponseDTO;
import com.cts.springboot.dto.RoleStatusUpdateRequestDTO;
import com.cts.springboot.dto.RoleUpdateRequestDTO;
import com.cts.springboot.dto.UserRolesResponseDTO;
import com.cts.springboot.exception.DuplicateRoleAssignmentException;
import com.cts.springboot.exception.DuplicateRoleException;
import com.cts.springboot.exception.RoleAccessDeniedException;
import com.cts.springboot.exception.RoleAssignmentNotFoundException;
import com.cts.springboot.exception.RoleInUseException;
import com.cts.springboot.exception.RoleInactiveException;
import com.cts.springboot.exception.RoleNotFoundException;
import com.cts.springboot.exception.UserNotFoundException;
import com.cts.springboot.model.AuditLog;
import com.cts.springboot.model.Role;
import com.cts.springboot.model.Role.Status;
import com.cts.springboot.model.UserRole;
import com.cts.springboot.repository.AuditLogRepository;
import com.cts.springboot.repository.RoleRepository;
import com.cts.springboot.repository.UserRepository;
import com.cts.springboot.repository.UserRoleRepository;

@Service
public class RoleServiceImpl implements RoleService {

    private static final String MODULE = "RoleManagement";

    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;

    public RoleServiceImpl(RoleRepository roleRepository,
                           UserRoleRepository userRoleRepository,
                           UserRepository userRepository,
                           AuditLogRepository auditLogRepository) {
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
    }

    // ── CRUD ────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public RoleResponseDTO createRole(RoleCreateRequestDTO dto) {
        if (roleRepository.existsByRoleNameIgnoreCase(dto.getRoleName())) {
            throw new DuplicateRoleException("Role '" + dto.getRoleName() + "' already exists");
        }
        Role role = Role.builder()
                .roleName(dto.getRoleName())
                .permissions(normalize(dto.getPermissions()))
                .description(dto.getDescription())
                .status(Status.Active)
                .build();
        Role saved = roleRepository.save(role);
        audit("RoleCreated: " + saved.getRoleName());
        return toResponseDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public RoleResponseDTO getRoleById(Long roleID) {
        return toResponseDTO(findRole(roleID));
    }

    @Override
    @Transactional
    public RoleResponseDTO updateRole(Long roleID, RoleUpdateRequestDTO dto) {
        Role role = findRole(roleID);
        if (!role.getRoleName().equalsIgnoreCase(dto.getRoleName())
                && roleRepository.existsByRoleNameIgnoreCase(dto.getRoleName())) {
            throw new DuplicateRoleException("Role '" + dto.getRoleName() + "' already exists");
        }
        role.setRoleName(dto.getRoleName());
        role.setPermissions(normalize(dto.getPermissions()));
        role.setDescription(dto.getDescription());
        Role updated = roleRepository.save(role);
        audit("RoleUpdated: " + updated.getRoleName());
        return toResponseDTO(updated);
    }

    @Override
    @Transactional
    public RoleResponseDTO updateStatus(Long roleID, RoleStatusUpdateRequestDTO dto) {
        Role role = findRole(roleID);
        Status current = role.getStatus();
        Status target = dto.getStatus();
        if (current == target) {
            throw new RoleInactiveException("Role is already in '" + current + "' status.");
        }
        role.setStatus(target);
        Role updated = roleRepository.save(role);
        audit("RoleStatusChanged: " + role.getRoleName() + " " + current + " -> " + target);
        return toResponseDTO(updated);
    }

    @Override
    @Transactional
    public void deleteRole(Long roleID) {
        Role role = findRole(roleID);
        if (userRoleRepository.countByRoleID(roleID) > 0) {
            throw new RoleInUseException(
                    "Role '" + role.getRoleName() + "' cannot be deleted while assigned to users.");
        }
        roleRepository.delete(role);
        audit("RoleDeleted: " + role.getRoleName());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RoleResponseDTO> getAllRoles(Status status, String roleName, Pageable pageable) {
        return roleRepository.findAllWithFilters(status, roleName, pageable)
                .map(this::toResponseDTO);
    }

    // ── Assignment ──────────────────────────────────────────────────────────

    @Override
    @Transactional
    public UserRolesResponseDTO assignRole(RoleAssignmentRequestDTO dto) {
        ensureUserExists(dto.getUserID());
        Role role = findRole(dto.getRoleID());
        if (role.getStatus() != Status.Active) {
            throw new RoleInactiveException(
                    "Role '" + role.getRoleName() + "' is inactive and cannot be assigned.");
        }
        if (userRoleRepository.existsByUserIDAndRoleID(dto.getUserID(), dto.getRoleID())) {
            throw new DuplicateRoleAssignmentException(
                    "User " + dto.getUserID() + " already has role '" + role.getRoleName() + "'");
        }
        userRoleRepository.save(UserRole.builder()
                .userID(dto.getUserID()).roleID(dto.getRoleID()).build());
        audit("RoleAssigned: role=" + role.getRoleName() + " user=" + dto.getUserID());
        return getUserRoles(dto.getUserID());
    }

    @Override
    @Transactional
    public void revokeRole(RoleAssignmentRequestDTO dto) {
        ensureUserExists(dto.getUserID());
        UserRole assignment = userRoleRepository
                .findByUserIDAndRoleID(dto.getUserID(), dto.getRoleID())
                .orElseThrow(() -> new RoleAssignmentNotFoundException(
                        "User " + dto.getUserID() + " does not have role " + dto.getRoleID()));
        userRoleRepository.delete(assignment);
        audit("RoleRevoked: role=" + dto.getRoleID() + " user=" + dto.getUserID());
    }

    @Override
    @Transactional(readOnly = true)
    public UserRolesResponseDTO getUserRoles(Long userID) {
        ensureUserExists(userID);
        List<Role> roles = assignedRoles(userID);
        List<RoleResponseDTO> roleDTOs = roles.stream()
                .map(this::toResponseDTO).collect(Collectors.toList());
        Set<String> effective = resolveEffectivePermissions(roles);
        return UserRolesResponseDTO.builder()
                .userID(userID)
                .roles(roleDTOs)
                .effectivePermissions(new ArrayList<>(effective))
                .build();
    }

    // ── Permission enforcement ────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public Set<String> getEffectivePermissions(Long userID) {
        return resolveEffectivePermissions(assignedRoles(userID));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasPermission(Long userID, String permission) {
        return permissionGranted(resolveEffectivePermissions(assignedRoles(userID)), permission);
    }

    @Override
    @Transactional(readOnly = true)
    public void checkPermission(Long userID, String permission) {
        if (!hasPermission(userID, permission)) {
            throw new RoleAccessDeniedException(
                    "Access denied: user " + userID + " lacks permission '" + permission + "'");
        }
    }

    /**
     * Resolves the effective permission set for a set of assigned roles, honouring the
     * role hierarchy: a Vocational Admin (super) role inherits ALL permissions ("*").
     * Only {@link Status#Active} roles contribute. Pure function — no I/O — to keep the
     * hierarchy logic unit-testable in isolation.
     */
    public static Set<String> resolveEffectivePermissions(List<Role> roles) {
        Set<String> effective = new LinkedHashSet<>();
        if (roles == null) {
            return effective;
        }
        for (Role role : roles) {
            if (role == null || role.getStatus() != Status.Active) {
                continue;
            }
            if (role.isSuperRole()) {
                effective.clear();
                effective.add(Role.ALL_PERMISSIONS);
                return effective;
            }
            if (role.getPermissions() != null) {
                effective.addAll(role.getPermissions());
            }
        }
        return effective;
    }

    /** True if the effective permission set grants {@code permission} (wildcard aware). */
    public static boolean permissionGranted(Set<String> effective, String permission) {
        return effective != null
                && (effective.contains(Role.ALL_PERMISSIONS) || effective.contains(permission));
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private List<Role> assignedRoles(Long userID) {
        List<Long> roleIDs = userRoleRepository.findByUserID(userID).stream()
                .map(UserRole::getRoleID).collect(Collectors.toList());
        return roleIDs.isEmpty() ? new ArrayList<>() : roleRepository.findByRoleIDIn(roleIDs);
    }

    private Role findRole(Long roleID) {
        return roleRepository.findById(roleID)
                .orElseThrow(() -> new RoleNotFoundException("Role not found with ID: " + roleID));
    }

    private void ensureUserExists(Long userID) {
        if (!userRepository.existsById(userID)) {
            throw new UserNotFoundException("User not found with ID: " + userID);
        }
    }

    private List<String> normalize(List<String> permissions) {
        if (permissions == null) {
            return new ArrayList<>();
        }
        return permissions.stream()
                .filter(p -> p != null && !p.isBlank())
                .map(String::trim)
                .distinct()
                .collect(Collectors.toList());
    }

    private void audit(String action) {
        auditLogRepository.save(AuditLog.builder()
                .userID(0L).action(action).module(MODULE).build());
    }

    private RoleResponseDTO toResponseDTO(Role r) {
        return RoleResponseDTO.builder()
                .roleID(r.getRoleID())
                .roleName(r.getRoleName())
                .permissions(new ArrayList<>(r.getPermissions()))
                .description(r.getDescription())
                .status(r.getStatus())
                .build();
    }
}
