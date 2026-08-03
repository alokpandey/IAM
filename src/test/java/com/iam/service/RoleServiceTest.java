package com.iam.service;

import com.iam.dto.CreateRoleRequest;
import com.iam.dto.RoleDTO;
import com.iam.dto.RolePermissionDTO;
import com.iam.entity.Role;
import com.iam.entity.RolePermission;
import com.iam.exception.ResourceAlreadyExistsException;
import com.iam.repository.RolePermissionRepository;
import com.iam.repository.RoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

/**
 * qcell
 * unit tests for role service
 */
@ExtendWith(MockitoExtension.class)
class RoleServiceTest {

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private RolePermissionRepository rolePermissionRepository;

    @Mock
    private SecurityContextService securityContextService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private RoleService roleService;

    private UUID tenantId;
    private String userEmail;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        userEmail = "test@example.com";

        when(securityContextService.getCustomerId()).thenReturn(tenantId);
        when(securityContextService.getUserEmail()).thenReturn(userEmail);
    }

    @Test
    void createRole_success() {
        // given
        CreateRoleRequest request = CreateRoleRequest.builder()
                .roleName("site-admin")
                .description("Site administrator role")
                .applicableScopes("[\"SITE\"]")
                .permissions(List.of(
                        RolePermissionDTO.builder()
                                .permissionAction("device.read")
                                .build(),
                        RolePermissionDTO.builder()
                                .permissionAction("device.write")
                                .build()
                ))
                .build();

        Role savedRole = Role.builder()
                .roleId(UUID.randomUUID())
                .tenantId(tenantId)
                .roleName("site-admin")
                .description("Site administrator role")
                .applicableScopes("[\"SITE\"]")
                .isSystemRole(false)
                .isActive(true)
                .isDeleted(false)
                .createdAtUTC(LocalDateTime.now())
                .updatedAtUTC(LocalDateTime.now())
                .createdBy(userEmail)
                .updatedBy(userEmail)
                .permissions(new ArrayList<>())
                .build();

        when(roleRepository.existsByRoleNameAndTenantId("site-admin", tenantId)).thenReturn(false);
        when(roleRepository.save(any(Role.class))).thenReturn(savedRole);
        when(rolePermissionRepository.save(any(RolePermission.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        RoleDTO result = roleService.createRole(request, null);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getRoleName()).isEqualTo("site-admin");
        assertThat(result.getDescription()).isEqualTo("Site administrator role");
        assertThat(result.getApplicableScopes()).isEqualTo("[\"SITE\"]");
        assertThat(result.getTenantId()).isEqualTo(tenantId);
        assertThat(result.getIsSystemRole()).isFalse();

        verify(roleRepository).existsByRoleNameAndTenantId("site-admin", tenantId);
        verify(roleRepository).save(any(Role.class));
        verify(rolePermissionRepository, times(2)).save(any(RolePermission.class));
        verify(auditService).logAction(eq(tenantId), isNull(), eq("ROLE_CREATED"), eq("Role"), any(), any(), eq(true));
    }

    @Test
    void createRole_duplicateName_throwsException() {
        // given
        CreateRoleRequest request = CreateRoleRequest.builder()
                .roleName("site-admin")
                .description("Site administrator role")
                .applicableScopes("[\"SITE\"]")
                .permissions(List.of())
                .build();

        when(roleRepository.existsByRoleNameAndTenantId("site-admin", tenantId)).thenReturn(true);

        // when/then
        assertThatThrownBy(() -> roleService.createRole(request, null))
                .isInstanceOf(ResourceAlreadyExistsException.class)
                .hasMessageContaining("Role already exists");

        verify(roleRepository).existsByRoleNameAndTenantId("site-admin", tenantId);
        verify(roleRepository, never()).save(any());
        verify(auditService, never()).logAction(any(), any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    void createRole_invalidApplicableScopes_throwsException() {
        // given
        CreateRoleRequest request = CreateRoleRequest.builder()
                .roleName("site-admin")
                .description("Site administrator role")
                .applicableScopes("INVALID")
                .permissions(List.of())
                .build();

        when(roleRepository.existsByRoleNameAndTenantId("site-admin", tenantId)).thenReturn(false);

        // when/then
        assertThatThrownBy(() -> roleService.createRole(request, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be a valid JSON array");
    }
}

