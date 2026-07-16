package com.cts.springboot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.cts.springboot.dto.RoleAssignmentRequestDTO;
import com.cts.springboot.dto.UserRolesResponseDTO;
import com.cts.springboot.exception.DuplicateRoleAssignmentException;
import com.cts.springboot.exception.RoleAccessDeniedException;
import com.cts.springboot.exception.RoleAssignmentNotFoundException;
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

@ExtendWith(MockitoExtension.class)
class RoleServiceImplTest {

    @Mock private RoleRepository roleRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuditLogRepository auditLogRepository;

    @InjectMocks private RoleServiceImpl service;

    private Role role(Long id, String name, Status status, String... perms) {
        return Role.builder().roleID(id).roleName(name).status(status)
                .permissions(List.of(perms)).build();
    }

    // ── Pure hierarchy / permission-resolution logic ──────────────────────────

    @Test
    void resolveEffectivePermissions_unionsActiveRolePermissions() {
        Set<String> result = RoleServiceImpl.resolveEffectivePermissions(List.of(
                role(1L, Role.TRAINEE, Status.Active, "TRAINEE_READ", "OJT_LOG_CREATE"),
                role(2L, Role.EMPLOYER, Status.Active, "VACANCY_CREATE")));

        assertThat(result).containsExactlyInAnyOrder(
                "TRAINEE_READ", "OJT_LOG_CREATE", "VACANCY_CREATE");
    }

    @Test
    void resolveEffectivePermissions_vocationalAdminInheritsAllPermissions() {
        Set<String> result = RoleServiceImpl.resolveEffectivePermissions(List.of(
                role(1L, Role.TRAINEE, Status.Active, "TRAINEE_READ"),
                role(2L, Role.VOCATIONAL_ADMIN, Status.Active)));

        assertThat(result).containsExactly(Role.ALL_PERMISSIONS);
    }

    @Test
    void resolveEffectivePermissions_ignoresInactiveRoles() {
        Set<String> result = RoleServiceImpl.resolveEffectivePermissions(List.of(
                role(1L, Role.ASSESSOR, Status.Inactive, "RESULT_PUBLISH"),
                role(2L, Role.EMPLOYER, Status.Active, "VACANCY_CREATE")));

        assertThat(result).containsExactly("VACANCY_CREATE");
    }

    @Test
    void permissionGranted_respectsWildcard() {
        assertThat(RoleServiceImpl.permissionGranted(Set.of(Role.ALL_PERMISSIONS), "ANY")).isTrue();
        assertThat(RoleServiceImpl.permissionGranted(Set.of("VACANCY_CREATE"), "VACANCY_CREATE")).isTrue();
        assertThat(RoleServiceImpl.permissionGranted(Set.of("VACANCY_CREATE"), "STIPEND_PAY")).isFalse();
    }

    // ── Assignment ────────────────────────────────────────────────────────────

    @Test
    void assignRole_success_returnsEffectivePermissions() {
        RoleAssignmentRequestDTO req = new RoleAssignmentRequestDTO();
        req.setUserID(10L);
        req.setRoleID(2L);

        Role employer = role(2L, Role.EMPLOYER, Status.Active, "VACANCY_CREATE");
        when(userRepository.existsById(10L)).thenReturn(true);
        when(roleRepository.findById(2L)).thenReturn(Optional.of(employer));
        when(userRoleRepository.existsByUserIDAndRoleID(10L, 2L)).thenReturn(false);
        // getUserRoles() reload
        when(userRoleRepository.findByUserID(10L)).thenReturn(List.of(
                UserRole.builder().userID(10L).roleID(2L).build()));
        when(roleRepository.findByRoleIDIn(List.of(2L))).thenReturn(List.of(employer));

        UserRolesResponseDTO result = service.assignRole(req);

        assertThat(result.getUserID()).isEqualTo(10L);
        assertThat(result.getEffectivePermissions()).containsExactly("VACANCY_CREATE");
        verify(userRoleRepository).save(any(UserRole.class));
        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    void assignRole_duplicate_throws() {
        RoleAssignmentRequestDTO req = new RoleAssignmentRequestDTO();
        req.setUserID(10L);
        req.setRoleID(2L);

        when(userRepository.existsById(10L)).thenReturn(true);
        when(roleRepository.findById(2L)).thenReturn(Optional.of(role(2L, Role.EMPLOYER, Status.Active)));
        when(userRoleRepository.existsByUserIDAndRoleID(10L, 2L)).thenReturn(true);

        assertThatThrownBy(() -> service.assignRole(req))
                .isInstanceOf(DuplicateRoleAssignmentException.class);
        verify(userRoleRepository, never()).save(any());
    }

    @Test
    void assignRole_inactiveRole_throws() {
        RoleAssignmentRequestDTO req = new RoleAssignmentRequestDTO();
        req.setUserID(10L);
        req.setRoleID(2L);

        when(userRepository.existsById(10L)).thenReturn(true);
        when(roleRepository.findById(2L)).thenReturn(Optional.of(role(2L, Role.EMPLOYER, Status.Inactive)));

        assertThatThrownBy(() -> service.assignRole(req))
                .isInstanceOf(RoleInactiveException.class);
        verify(userRoleRepository, never()).save(any());
    }

    @Test
    void assignRole_userNotFound_throws() {
        RoleAssignmentRequestDTO req = new RoleAssignmentRequestDTO();
        req.setUserID(99L);
        req.setRoleID(2L);

        when(userRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.assignRole(req))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void assignRole_roleNotFound_throws() {
        RoleAssignmentRequestDTO req = new RoleAssignmentRequestDTO();
        req.setUserID(10L);
        req.setRoleID(404L);

        when(userRepository.existsById(10L)).thenReturn(true);
        when(roleRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.assignRole(req))
                .isInstanceOf(RoleNotFoundException.class);
    }

    @Test
    void revokeRole_success_deletesAssignment() {
        RoleAssignmentRequestDTO req = new RoleAssignmentRequestDTO();
        req.setUserID(10L);
        req.setRoleID(2L);

        UserRole assignment = UserRole.builder().userRoleID(5L).userID(10L).roleID(2L).build();
        when(userRepository.existsById(10L)).thenReturn(true);
        when(userRoleRepository.findByUserIDAndRoleID(10L, 2L)).thenReturn(Optional.of(assignment));

        service.revokeRole(req);

        verify(userRoleRepository).delete(assignment);
    }

    @Test
    void revokeRole_notAssigned_throws() {
        RoleAssignmentRequestDTO req = new RoleAssignmentRequestDTO();
        req.setUserID(10L);
        req.setRoleID(2L);

        when(userRepository.existsById(10L)).thenReturn(true);
        when(userRoleRepository.findByUserIDAndRoleID(10L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.revokeRole(req))
                .isInstanceOf(RoleAssignmentNotFoundException.class);
        verify(userRoleRepository, never()).delete(any());
    }

    // ── Permission enforcement ────────────────────────────────────────────────

    @Test
    void getEffectivePermissions_forVocationalAdmin_returnsWildcard() {
        when(userRoleRepository.findByUserID(10L)).thenReturn(List.of(
                UserRole.builder().userID(10L).roleID(6L).build()));
        when(roleRepository.findByRoleIDIn(List.of(6L))).thenReturn(List.of(
                role(6L, Role.VOCATIONAL_ADMIN, Status.Active)));

        assertThat(service.getEffectivePermissions(10L)).containsExactly(Role.ALL_PERMISSIONS);
    }

    @Test
    void hasPermission_grantedAndDenied() {
        when(userRoleRepository.findByUserID(anyLong())).thenReturn(List.of(
                UserRole.builder().userID(10L).roleID(2L).build()));
        when(roleRepository.findByRoleIDIn(List.of(2L))).thenReturn(List.of(
                role(2L, Role.EMPLOYER, Status.Active, "VACANCY_CREATE")));

        assertThat(service.hasPermission(10L, "VACANCY_CREATE")).isTrue();
        assertThat(service.hasPermission(10L, "STIPEND_PAY")).isFalse();
    }

    @Test
    void checkPermission_missing_throwsForbidden() {
        when(userRoleRepository.findByUserID(10L)).thenReturn(List.of(
                UserRole.builder().userID(10L).roleID(2L).build()));
        when(roleRepository.findByRoleIDIn(List.of(2L))).thenReturn(List.of(
                role(2L, Role.EMPLOYER, Status.Active, "VACANCY_CREATE")));

        assertThatThrownBy(() -> service.checkPermission(10L, "STIPEND_PAY"))
                .isInstanceOf(RoleAccessDeniedException.class)
                .hasMessageContaining("STIPEND_PAY");
    }

    @Test
    void checkPermission_granted_doesNotThrow() {
        when(userRoleRepository.findByUserID(10L)).thenReturn(List.of(
                UserRole.builder().userID(10L).roleID(6L).build()));
        when(roleRepository.findByRoleIDIn(List.of(6L))).thenReturn(List.of(
                role(6L, Role.VOCATIONAL_ADMIN, Status.Active)));

        service.checkPermission(10L, "ANYTHING"); // no exception
    }
}
