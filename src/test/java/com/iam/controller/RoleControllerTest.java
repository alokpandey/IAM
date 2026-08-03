package com.iam.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iam.dto.CreateRoleRequest;
import com.iam.dto.RoleDTO;
import com.iam.dto.RolePermissionDTO;
import com.iam.exception.ResourceAlreadyExistsException;
import com.iam.service.RoleService;
import com.iam.service.SecurityContextService;
import com.qcell.iam.security.aspect.PermissionCheckAspect;
import com.qcell.iam.security.aspect.RoleAuthorizationAspect;
import com.qcell.iam.security.service.PermissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * qcell
 * unit tests for role controller
 */
@WebMvcTest(RoleController.class)
@ActiveProfiles("test")
@Import({RoleAuthorizationAspect.class, PermissionCheckAspect.class})
@EnableAspectJAutoProxy
class RoleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private RoleService roleService;

    @MockBean
    private PermissionService permissionService;

    @MockBean
    private SecurityContextService securityContextService;

    @BeforeEach
    void setUp() {
        // default: user has iam.role.create permission (for most tests)
        when(permissionService.getUserPermissions(any())).thenReturn(List.of("iam.role.create"));
    }

    @Test
    @WithMockUser(authorities = {"role.admin"})
    void createRole_success() throws Exception {
        // given
        CreateRoleRequest request = CreateRoleRequest.builder()
                .roleName("site-admin")
                .description("Site administrator role")
                .applicableScopes("[\"SITE\"]")
                .permissions(List.of(
                        RolePermissionDTO.builder()
                                .permissionAction("device.read")
                                .build()
                ))
                .build();

        UUID roleId = UUID.randomUUID();
        UUID tenantId = UUID.randomUUID();

        RoleDTO response = RoleDTO.builder()
                .roleId(roleId)
                .tenantId(tenantId)
                .roleName("site-admin")
                .description("Site administrator role")
                .applicableScopes("[\"SITE\"]")
                .isSystemRole(false)
                .permissions(List.of(
                        RolePermissionDTO.builder()
                                .permissionAction("device.read")
                                .build()
                ))
                .isActive(true)
                .createdAtUTC(LocalDateTime.now())
                .createdBy("test@example.com")
                .updatedAtUTC(LocalDateTime.now())
                .updatedBy("test@example.com")
                .build();

        // mock permission service to return required permission
        when(permissionService.getUserPermissions(any())).thenReturn(List.of("iam.role.create"));
        when(roleService.createRole(any(CreateRoleRequest.class), any())).thenReturn(response);

        // when/then
        mockMvc.perform(post("/roles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roleId").value(roleId.toString()))
                .andExpect(jsonPath("$.roleName").value("site-admin"))
                .andExpect(jsonPath("$.description").value("Site administrator role"))
                .andExpect(jsonPath("$.applicableScopes").value("[\"SITE\"]"))
                .andExpect(jsonPath("$.isSystemRole").value(false))
                .andExpect(jsonPath("$.permissions[0].permissionAction").value("device.read"));
    }

    @Test
    @WithMockUser(authorities = {"role.admin"})
    void createRole_duplicateName_returnsBadRequest() throws Exception {
        // given
        CreateRoleRequest request = CreateRoleRequest.builder()
                .roleName("site-admin")
                .description("Site administrator role")
                .applicableScopes("[\"SITE\"]")
                .permissions(List.of())
                .build();

        // mock permission service to return iam.role.create permission
        when(permissionService.getUserPermissions(any())).thenReturn(List.of("iam.role.create"));

        when(roleService.createRole(any(CreateRoleRequest.class), any()))
                .thenThrow(new ResourceAlreadyExistsException("Role already exists: site-admin"));

        // when/then
        mockMvc.perform(post("/roles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_ALREADY_EXISTS"));
    }

    @Test
    @WithMockUser(authorities = {"role.admin"})
    void createRole_invalidRoleName_returnsBadRequest() throws Exception {
        // given - role name with invalid characters
        CreateRoleRequest request = CreateRoleRequest.builder()
                .roleName("site admin!") // spaces and special chars not allowed
                .description("Site administrator role")
                .applicableScopes("[\"SITE\"]")
                .permissions(List.of())
                .build();

        // mock permission service to return iam.role.create permission
        when(permissionService.getUserPermissions(any())).thenReturn(List.of("iam.role.create"));

        // when/then
        mockMvc.perform(post("/roles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
    }

    @Test
    @WithMockUser(authorities = {"user.read"})
    void createRole_insufficientPermissions_returnsForbidden() throws Exception {
        // given - user has NO iam.role.create permission
        when(permissionService.getUserPermissions(any())).thenReturn(Collections.emptyList());

        CreateRoleRequest request = CreateRoleRequest.builder()
                .roleName("site-admin")
                .description("Site administrator role")
                .applicableScopes("[\"SITE\"]")
                .permissions(List.of())
                .build();

        // mock permission service to return empty permissions (user doesn't have iam.role.create)
        when(permissionService.getUserPermissions(any())).thenReturn(Collections.emptyList());

        // when/then - should be forbidden due to missing iam.role.create permission
        mockMvc.perform(post("/roles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }
}

