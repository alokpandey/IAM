package com.iam.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iam.dto.CheckAccessRequest;
import com.iam.dto.CheckAccessResponse;
import com.iam.service.AuthService;
import com.iam.service.OpaAuthorizationService;
import com.iam.service.SecurityContextService;
import com.qcell.iam.security.aspect.PermissionCheckAspect;
import com.qcell.iam.security.aspect.RoleAuthorizationAspect;
import com.qcell.iam.security.service.PermissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * qcell
 * unit tests for auth controller - checkAccess endpoint
 *
 * SECURITY MODEL - tests for three use cases:
 * 1. Self-check: regular users checking their own access (no userId/tenantId in request)
 * 2. Admin override: iam admins checking other users in same tenant (userId in request, requires permission)
 * 3. Service Principal: SPs checking any user in any tenant (userId + tenantId in request, requires role)
 */
@WebMvcTest(AuthController.class)
@ActiveProfiles("test")
@Import({RoleAuthorizationAspect.class, PermissionCheckAspect.class})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AuthService authService;

    @MockBean
    private OpaAuthorizationService opaAuthorizationService;

    @MockBean
    private SecurityContextService securityContextService;

    @MockBean
    private PermissionService permissionService;

    @MockBean
    private JwtDecoder jwtDecoder;

    private UUID userId;
    private UUID tenantId;
    private UUID resourceId;
    private String action;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        tenantId = UUID.randomUUID();
        resourceId = UUID.randomUUID();
        action = "device.read";

        // mock permission service to allow all operations for tests
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList(
                "iam.auth.validate", "iam.auth.check-access"
        ));

        // SECURITY FIX: mock SecurityContextService to return userId and tenantId from JWT
        // (simulates the authenticated SecurityContext that Spring Security populates)
        when(securityContextService.getUserId()).thenReturn(userId);
        when(securityContextService.getCustomerId()).thenReturn(tenantId);
    }

    /**
     * SECURITY FIX (PR #35): userId and tenantId derived from SecurityContext
     */
    @Test
    @WithMockUser
    void checkAccess_shouldSucceed_whenAuthenticated() throws Exception {
        // given
        CheckAccessRequest request = CheckAccessRequest.builder()
                .action(action)
                .resourceId(resourceId)
                .build();

        OpaAuthorizationService.AuthorizationDecision decision =
                OpaAuthorizationService.AuthorizationDecision.allowed();
        when(opaAuthorizationService.checkAccess(eq(userId), eq(action), eq(resourceId), eq(tenantId)))
                .thenReturn(decision);

        // when/then
        mockMvc.perform(post("/auth/check-access")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true))
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.action").value(action))
                .andExpect(jsonPath("$.resourceId").value(resourceId.toString()))
                .andExpect(jsonPath("$.tenantId").value(tenantId.toString()));
    }

    /**
     * SECURITY FIX (PR #35): Access denied when userId not in SecurityContext
     */
    @Test
    @WithMockUser
    void checkAccess_shouldReturn401_whenUserIdNotInSecurityContext() throws Exception {
        // given
        CheckAccessRequest request = CheckAccessRequest.builder()
                .action(action)
                .resourceId(resourceId)
                .build();

        // mock securityContextService to return null (user not found in DB)
        when(securityContextService.getUserId()).thenReturn(null);

        // when/then
        mockMvc.perform(post("/auth/check-access")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    /**
     * SECURITY FIX (PR #35): Access denied when tenantId not in SecurityContext
     */
    @Test
    @WithMockUser
    void checkAccess_shouldReturn401_whenTenantIdNotInSecurityContext() throws Exception {
        // given
        CheckAccessRequest request = CheckAccessRequest.builder()
                .action(action)
                .resourceId(resourceId)
                .build();

        // mock securityContextService to return null tenantId
        when(securityContextService.getCustomerId()).thenReturn(null);

        // when/then
        mockMvc.perform(post("/auth/check-access")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    // ============================================================
    // SCENARIO 2: Admin Override Tests
    // ============================================================

    /**
     * Admin override: IAM admin can check access for other users in SAME tenant
     * Requires 'iam.auth.check-access' permission
     */
    @Test
    @WithMockUser
    void checkAccess_adminOverride_shouldSucceed_whenAdminHasPermission() throws Exception {
        // given: admin checking access for another user
        UUID targetUserId = UUID.randomUUID();
        CheckAccessRequest request = CheckAccessRequest.builder()
                .userId(targetUserId)  // admin provides userId
                .action(action)
                .resourceId(resourceId)
                .build();

        // mock permission check to return true (admin has iam.auth.check-access)
        when(permissionService.hasPermission(any(), eq("iam.auth.check-access"))).thenReturn(true);

        OpaAuthorizationService.AuthorizationDecision decision =
                OpaAuthorizationService.AuthorizationDecision.allowed();
        when(opaAuthorizationService.checkAccess(eq(targetUserId), eq(action), eq(resourceId), eq(tenantId)))
                .thenReturn(decision);

        // when/then
        mockMvc.perform(post("/auth/check-access")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true))
                .andExpect(jsonPath("$.userId").value(targetUserId.toString()))
                .andExpect(jsonPath("$.tenantId").value(tenantId.toString()));
    }

    /**
     * Admin override: should fail when admin lacks 'iam.auth.check-access' permission
     */
    @Test
    @WithMockUser
    void checkAccess_adminOverride_shouldReturn403_whenAdminLacksPermission() throws Exception {
        // given: admin trying to check another user without permission
        UUID targetUserId = UUID.randomUUID();
        CheckAccessRequest request = CheckAccessRequest.builder()
                .userId(targetUserId)
                .action(action)
                .resourceId(resourceId)
                .build();

        // mock permission check to return false (admin lacks permission)
        when(permissionService.hasPermission(any(), eq("iam.auth.check-access"))).thenReturn(false);

        // when/then
        mockMvc.perform(post("/auth/check-access")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    /**
     * Admin override: should reject when admin tries to override tenantId (tenant isolation)
     */
    @Test
    @WithMockUser
    void checkAccess_adminOverride_shouldReturn400_whenTryingToOverrideTenantId() throws Exception {
        // given: admin trying to check user in different tenant
        UUID targetUserId = UUID.randomUUID();
        UUID differentTenantId = UUID.randomUUID();
        CheckAccessRequest request = CheckAccessRequest.builder()
                .userId(targetUserId)
                .tenantId(differentTenantId)  // trying to override tenantId
                .action(action)
                .resourceId(resourceId)
                .build();

        // mock permission check to return true
        when(permissionService.hasPermission(any(), eq("iam.auth.check-access"))).thenReturn(true);

        // when/then: should reject cross-tenant attempt
        mockMvc.perform(post("/auth/check-access")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    // ============================================================
    // SCENARIO 3: Service Principal Delegation Tests
    // ============================================================

    /**
     * Service Principal: can check access for any user in any tenant (cross-tenant)
     * Requires 'iam.authorization.delegate' Azure Entra app role
     */
    @Test
    @WithMockUser
    void checkAccess_servicePrincipal_shouldSucceed_whenHasDelegateRole() throws Exception {
        // given: SP checking access for user in different tenant
        UUID targetUserId = UUID.randomUUID();
        UUID targetTenantId = UUID.randomUUID();
        CheckAccessRequest request = CheckAccessRequest.builder()
                .userId(targetUserId)
                .tenantId(targetTenantId)
                .action(action)
                .resourceId(resourceId)
                .build();

        // mock as service principal with delegate role
        when(securityContextService.isServicePrincipal()).thenReturn(true);
        when(securityContextService.hasRole("iam.authorization.delegate")).thenReturn(true);

        OpaAuthorizationService.AuthorizationDecision decision =
                OpaAuthorizationService.AuthorizationDecision.allowed();
        when(opaAuthorizationService.checkAccess(eq(targetUserId), eq(action), eq(resourceId), eq(targetTenantId)))
                .thenReturn(decision);

        // when/then
        mockMvc.perform(post("/auth/check-access")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true))
                .andExpect(jsonPath("$.userId").value(targetUserId.toString()))
                .andExpect(jsonPath("$.tenantId").value(targetTenantId.toString()));
    }

    /**
     * Service Principal: should fail when SP lacks 'iam.authorization.delegate' role
     */
    @Test
    @WithMockUser
    void checkAccess_servicePrincipal_shouldReturn400_whenLacksDelegateRole() throws Exception {
        // given: SP without delegate role trying to check access
        UUID targetUserId = UUID.randomUUID();
        UUID targetTenantId = UUID.randomUUID();
        CheckAccessRequest request = CheckAccessRequest.builder()
                .userId(targetUserId)
                .tenantId(targetTenantId)
                .action(action)
                .resourceId(resourceId)
                .build();

        // mock as service principal WITHOUT delegate role
        when(securityContextService.isServicePrincipal()).thenReturn(true);
        when(securityContextService.hasRole("iam.authorization.delegate")).thenReturn(false);

        // when/then
        mockMvc.perform(post("/auth/check-access")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    /**
     * Service Principal: should require both userId and tenantId
     */
    @Test
    @WithMockUser
    void checkAccess_servicePrincipal_shouldReturn400_whenMissingTenantId() throws Exception {
        // given: SP providing userId but not tenantId
        UUID targetUserId = UUID.randomUUID();
        CheckAccessRequest request = CheckAccessRequest.builder()
                .userId(targetUserId)
                // tenantId is null
                .action(action)
                .resourceId(resourceId)
                .build();

        // mock as service principal with delegate role
        when(securityContextService.isServicePrincipal()).thenReturn(true);
        when(securityContextService.hasRole("iam.authorization.delegate")).thenReturn(true);

        // when/then: should require tenantId for SP
        mockMvc.perform(post("/auth/check-access")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }
}

