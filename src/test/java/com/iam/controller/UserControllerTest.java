package com.iam.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iam.service.SecurityContextService;
import com.iam.service.UserManagementService;
import com.qcell.iam.common.dto.UserRequest;
import com.qcell.iam.common.dto.UserResponse;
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
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * qcell
 * unit tests for user controller
 * tests user rest api endpoints with role and permission-based authorization
 */
@WebMvcTest(UserController.class)
@ActiveProfiles("test")
@Import({RoleAuthorizationAspect.class, PermissionCheckAspect.class})
@EnableAspectJAutoProxy
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserManagementService userManagementService;

    @MockBean
    private SecurityContextService securityContextService;

    @MockBean
    private PermissionService permissionService;

    private UUID tenantId;
    private UUID userId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        userId = UUID.randomUUID();

        // mock security context service
        when(securityContextService.getCustomerId()).thenReturn(tenantId);
        when(securityContextService.getUserEmail()).thenReturn("test@example.com");

        // mock permission service to return all user permissions (for tests with roles)
        // individual permission-based tests will override this mock
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList(
                "iam.user.create", "iam.user.read", "iam.user.update", "iam.user.delete",
                "iam.user.list", "iam.user.activate", "iam.user.deactivate"
        ));
    }

    // ========================================
    // Role-Based Authorization Tests (Service Principals)
    // ========================================

    @Test
    @WithMockUser(authorities = {"user.write"})
    void createUser_shouldSucceed_whenUserHasRole() throws Exception {
        // given
        UserRequest request = createUserRequest("newuser@example.com");
        UserResponse response = createUserResponse(userId, "newuser@example.com");

        when(userManagementService.createUser(any(UserRequest.class), eq(tenantId), eq("test@example.com")))
                .thenReturn(response);

        // when/then
        mockMvc.perform(post("/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("newuser@example.com"));
    }

    @Test
    @WithMockUser(authorities = {"user.read"})
    void getUserById_shouldSucceed_whenUserHasRole() throws Exception {
        // given
        UserResponse response = createUserResponse(userId, "user@example.com");
        when(userManagementService.getUserById(eq(userId), eq(tenantId))).thenReturn(response);

        // when/then
        mockMvc.perform(get("/users/{userId}", userId)
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.databaseId").value(userId.toString()))
                .andExpect(jsonPath("$.email").value("user@example.com"));
    }

    @Test
    @WithMockUser(authorities = {"user.read"})
    void getAllUsers_shouldSucceed_whenUserHasRole() throws Exception {
        // given
        List<UserResponse> users = Arrays.asList(
                createUserResponse(UUID.randomUUID(), "user1@example.com"),
                createUserResponse(UUID.randomUUID(), "user2@example.com")
        );
        when(userManagementService.getActiveUsers(eq(tenantId))).thenReturn(users);

        // when/then
        mockMvc.perform(get("/users")
                .param("activeOnly", "true")
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].email").value("user1@example.com"))
                .andExpect(jsonPath("$[1].email").value("user2@example.com"));
    }

    @Test
    @WithMockUser(authorities = {"user.write"})
    void updateUser_shouldSucceed_whenUserHasRole() throws Exception {
        // given
        UserRequest request = createUserRequest("updated@example.com");
        UserResponse response = createUserResponse(userId, "updated@example.com");



        when(userManagementService.updateUser(eq(userId), any(UserRequest.class), eq(tenantId), eq("test@example.com")))
                .thenReturn(response);

        // when/then
        mockMvc.perform(put("/users/{userId}", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("updated@example.com"));
    }

    @Test
    @WithMockUser(authorities = {"user.admin"})
    void deleteUser_shouldSucceed_whenUserHasRole() throws Exception {
        // when/then
        mockMvc.perform(delete("/users/{userId}", userId)
                .with(csrf()))
                .andExpect(status().isNoContent());
    }

    // ========================================
    // Permission-Based Authorization Tests (Regular Users)
    // ========================================

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void createUser_shouldSucceed_whenUserHasPermission() throws Exception {
        // given - user has no JWT roles but has permission from database
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList("iam.user.create"));

        UserRequest request = createUserRequest("newuser@example.com");
        UserResponse response = createUserResponse(userId, "newuser@example.com");

        when(userManagementService.createUser(any(UserRequest.class), eq(tenantId), eq("test@example.com")))
                .thenReturn(response);

        // when/then - should succeed via permission-based authorization
        mockMvc.perform(post("/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("newuser@example.com"));
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void getUserById_shouldSucceed_whenUserHasPermission() throws Exception {
        // given
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList("iam.user.read"));

        UserResponse response = createUserResponse(userId, "user@example.com");
        when(userManagementService.getUserById(eq(userId), eq(tenantId))).thenReturn(response);

        // when/then
        mockMvc.perform(get("/users/{userId}", userId)
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("user@example.com"));
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void getUserByEmail_shouldSucceed_whenUserHasPermission() throws Exception {
        // given
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList("iam.user.read"));

        UserResponse response = createUserResponse(userId, "user@example.com");
        when(userManagementService.getUserByEmail(eq("user@example.com"), eq(tenantId))).thenReturn(response);

        // when/then
        mockMvc.perform(get("/users/email/{email}", "user@example.com")
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("user@example.com"));
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void getAllUsers_shouldSucceed_whenUserHasPermission() throws Exception {
        // given
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList("iam.user.list"));

        List<UserResponse> users = Arrays.asList(
                createUserResponse(UUID.randomUUID(), "user1@example.com"),
                createUserResponse(UUID.randomUUID(), "user2@example.com")
        );
        when(userManagementService.getActiveUsers(eq(tenantId))).thenReturn(users);

        // when/then
        mockMvc.perform(get("/users")
                .param("activeOnly", "true")
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void updateUser_shouldSucceed_whenUserHasPermission() throws Exception {
        // given
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList("iam.user.update"));

        UserRequest request = createUserRequest("updated@example.com");
        UserResponse response = createUserResponse(userId, "updated@example.com");

        when(userManagementService.updateUser(eq(userId), any(UserRequest.class), eq(tenantId), eq("test@example.com")))
                .thenReturn(response);

        // when/then
        mockMvc.perform(put("/users/{userId}", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("updated@example.com"));
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void deleteUser_shouldSucceed_whenUserHasPermission() throws Exception {
        // given
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList("iam.user.delete"));

        // when/then
        mockMvc.perform(delete("/users/{userId}", userId)
                .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void retrySync_shouldSucceed_whenUserHasPermission() throws Exception {
        // given
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList("iam.user.update"));

        UserResponse response = createUserResponse(userId, "user@example.com");
        when(userManagementService.retrySync(eq(userId), eq(tenantId), eq("test@example.com")))
                .thenReturn(response);

        // when/then
        mockMvc.perform(post("/users/{userId}/retry-sync", userId)
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("user@example.com"));
    }

    // ========================================
    // Negative Authorization Tests
    // ========================================

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void createUser_shouldDeny_whenUserHasNoRolesAndNoPermissions() throws Exception {
        // given - user has no JWT roles and no permissions in database
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList());

        UserRequest request = createUserRequest("newuser@example.com");

        // when/then - should be denied with 403 Forbidden
        mockMvc.perform(post("/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void getUserById_shouldDeny_whenUserHasNoRolesAndNoPermissions() throws Exception {
        // given - user has no JWT roles and no permissions in database
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList());

        // when/then - should be denied with 403 Forbidden
        mockMvc.perform(get("/users/{userId}", userId)
                .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void updateUser_shouldDeny_whenUserHasNoRolesAndNoPermissions() throws Exception {
        // given - user has no JWT roles and no permissions in database
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList());

        UserRequest request = createUserRequest("updated@example.com");

        // when/then - should be denied with 403 Forbidden
        mockMvc.perform(put("/users/{userId}", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void deleteUser_shouldDeny_whenUserHasNoRolesAndNoPermissions() throws Exception {
        // given - user has no JWT roles and no permissions in database
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList());

        // when/then - should be denied with 403 Forbidden
        mockMvc.perform(delete("/users/{userId}", userId)
                .with(csrf()))
                .andExpect(status().isForbidden());
    }

    // ========================================
    // Helper Methods
    // ========================================

    private UserRequest createUserRequest(String email) {
        return UserRequest.builder()
                .email(email)
                .displayName("Test User")
                .accountEnabled(true)
                .build();
    }

    private UserResponse createUserResponse(UUID userId, String email) {
        return UserResponse.builder()
                .databaseId(userId.toString())
                .id(userId.toString())
                .email(email)
                .displayName("Test User")
                .givenName("Test")
                .surname("User")
                .accountEnabled(true)
                .build();
    }
}
