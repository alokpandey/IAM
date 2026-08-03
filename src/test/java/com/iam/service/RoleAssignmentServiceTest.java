package com.iam.service;

import com.iam.dto.AssignRoleRequest;
import com.iam.dto.RoleAssignmentDTO;
import com.iam.dto.UpdateRoleAssignmentRequest;
import com.iam.entity.ResourceHierarchy;
import com.iam.entity.Role;
import com.iam.entity.RoleAssignment;
import com.iam.entity.User;
import com.iam.exception.ResourceNotFoundException;
import com.iam.repository.ResourceHierarchyRepository;
import com.iam.repository.RoleRepository;
import com.iam.repository.RoleAssignmentRepository;
import com.iam.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * qcell
 * unit tests for scope assignment service
 * tests role assignment with applicable scopes validation
 */
@ExtendWith(MockitoExtension.class)
class RoleAssignmentServiceTest {

    @Mock
    private RoleAssignmentRepository roleAssignmentRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private ResourceHierarchyRepository resourceHierarchyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SecurityContextService securityContextService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private RoleAssignmentService roleAssignmentService;

    private UUID tenantId;
    private UUID userId;
    private UUID roleId;
    private UUID organizationId;
    private UUID deviceId;
    private UUID assignmentId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        roleId = UUID.randomUUID();
        organizationId = UUID.randomUUID();
        deviceId = UUID.randomUUID();
        assignmentId = UUID.randomUUID();
    }

    @Test
    void assignRole_shouldAssignRole_whenValidRequest() {
        AssignRoleRequest request = AssignRoleRequest.builder()
                .userId(userId)
                .roleId(roleId)
                .resourceId(organizationId)
                .build();

        User user = createUser(userId);
        Role role = createRole(roleId, "organization-admin", "[\"ORGANIZATION\"]", tenantId);
        ResourceHierarchy resource = createResource(organizationId, "QCell Energy", "ORGANIZATION");
        RoleAssignment savedAssignment = createAssignment(assignmentId, userId, roleId, organizationId);

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(userRepository.findByIdAndCustomerId(eq(userId), eq(tenantId))).thenReturn(Optional.of(user));
        when(roleRepository.findById(eq(roleId))).thenReturn(Optional.of(role));
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(organizationId), eq(tenantId)))
                .thenReturn(Optional.of(resource));
        when(roleAssignmentRepository.existsByUserRoleAndResource(eq(userId), eq(roleId), eq(organizationId), eq(tenantId)))
                .thenReturn(false);
        when(roleAssignmentRepository.save(any(RoleAssignment.class))).thenReturn(savedAssignment);

        RoleAssignmentDTO result = roleAssignmentService.assignRole(request, tenantId);

        assertThat(result).isNotNull();
        assertThat(result.getUserId()).isEqualTo(userId);
        assertThat(result.getRoleId()).isEqualTo(roleId);
        assertThat(result.getResourceId()).isEqualTo(organizationId);

        verify(roleAssignmentRepository).save(any(RoleAssignment.class));
    }

    @Test
    void assignRole_shouldThrowException_whenUserNotFound() {
        AssignRoleRequest request = AssignRoleRequest.builder()
                .userId(userId)
                .roleId(roleId)
                .resourceId(organizationId)
                .build();

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(userRepository.findByIdAndCustomerId(eq(userId), eq(tenantId))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> roleAssignmentService.assignRole(request, tenantId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found");

        verify(roleAssignmentRepository, never()).save(any());
    }

    @Test
    void assignRole_shouldThrowException_whenRoleNotFound() {
        AssignRoleRequest request = AssignRoleRequest.builder()
                .userId(userId)
                .roleId(roleId)
                .resourceId(organizationId)
                .build();

        User user = createUser(userId);

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(userRepository.findByIdAndCustomerId(eq(userId), eq(tenantId))).thenReturn(Optional.of(user));
        when(roleRepository.findById(eq(roleId))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> roleAssignmentService.assignRole(request, tenantId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Role not found");

        verify(roleAssignmentRepository, never()).save(any());
    }

    @Test
    void assignRole_shouldThrowException_whenResourceNotFound() {
        AssignRoleRequest request = AssignRoleRequest.builder()
                .userId(userId)
                .roleId(roleId)
                .resourceId(organizationId)
                .build();

        User user = createUser(userId);
        Role role = createRole(roleId, "organization-admin", "[\"ORGANIZATION\"]", tenantId);

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(userRepository.findByIdAndCustomerId(eq(userId), eq(tenantId))).thenReturn(Optional.of(user));
        when(roleRepository.findById(eq(roleId))).thenReturn(Optional.of(role));
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(organizationId), eq(tenantId)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> roleAssignmentService.assignRole(request, tenantId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Resource not found");

        verify(roleAssignmentRepository, never()).save(any());
    }

    @Test
    void assignRole_shouldThrowException_whenRoleNotApplicableToResourceType() {
        AssignRoleRequest request = AssignRoleRequest.builder()
                .userId(userId)
                .roleId(roleId)
                .resourceId(deviceId)
                .build();

        User user = createUser(userId);
        Role role = createRole(roleId, "site-admin", "[\"ORGANIZATION\",\"COUNTRY\",\"REGION\",\"SITE\"]", tenantId);
        ResourceHierarchy resource = createResource(deviceId, "UPS-01", "DEVICE");

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(userRepository.findByIdAndCustomerId(eq(userId), eq(tenantId))).thenReturn(Optional.of(user));
        when(roleRepository.findById(eq(roleId))).thenReturn(Optional.of(role));
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(deviceId), eq(tenantId)))
                .thenReturn(Optional.of(resource));

        assertThatThrownBy(() -> roleAssignmentService.assignRole(request, tenantId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be assigned at resource type 'DEVICE'");

        verify(roleAssignmentRepository, never()).save(any());
    }

    @Test
    void assignRole_shouldAllowSystemRole_whenTenantIdIsNull() {
        AssignRoleRequest request = AssignRoleRequest.builder()
                .userId(userId)
                .roleId(roleId)
                .resourceId(organizationId)
                .build();

        User user = createUser(userId);
        Role systemRole = createRole(roleId, "organization-admin", "[\"ORGANIZATION\"]", null);
        ResourceHierarchy resource = createResource(organizationId, "QCell Energy", "ORGANIZATION");
        RoleAssignment savedAssignment = createAssignment(assignmentId, userId, roleId, organizationId);

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(userRepository.findByIdAndCustomerId(eq(userId), eq(tenantId))).thenReturn(Optional.of(user));
        when(roleRepository.findById(eq(roleId))).thenReturn(Optional.of(systemRole));
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(organizationId), eq(tenantId)))
                .thenReturn(Optional.of(resource));
        when(roleAssignmentRepository.existsByUserRoleAndResource(eq(userId), eq(roleId), eq(organizationId), eq(tenantId)))
                .thenReturn(false);
        when(roleAssignmentRepository.save(any(RoleAssignment.class))).thenReturn(savedAssignment);

        RoleAssignmentDTO result = roleAssignmentService.assignRole(request, tenantId);

        assertThat(result).isNotNull();
        verify(roleAssignmentRepository).save(any(RoleAssignment.class));
    }

    @Test
    void assignRole_shouldThrowException_whenDuplicateAssignment() {
        AssignRoleRequest request = AssignRoleRequest.builder()
                .userId(userId)
                .roleId(roleId)
                .resourceId(organizationId)
                .build();

        User user = createUser(userId);
        Role role = createRole(roleId, "organization-admin", "[\"ORGANIZATION\"]", tenantId);
        ResourceHierarchy resource = createResource(organizationId, "QCell Energy", "ORGANIZATION");

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(userRepository.findByIdAndCustomerId(eq(userId), eq(tenantId))).thenReturn(Optional.of(user));
        when(roleRepository.findById(eq(roleId))).thenReturn(Optional.of(role));
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(organizationId), eq(tenantId)))
                .thenReturn(Optional.of(resource));
        when(roleAssignmentRepository.existsByUserRoleAndResource(eq(userId), eq(roleId), eq(organizationId), eq(tenantId)))
                .thenReturn(true);

        assertThatThrownBy(() -> roleAssignmentService.assignRole(request, tenantId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already assigned");

        verify(roleAssignmentRepository, never()).save(any());
    }

    @Test
    void getUserAssignments_shouldReturnAllAssignments_forUser() {
        UUID role2Id = UUID.randomUUID();
        Role role1 = createRole(roleId, "organization-admin", "[\"ORGANIZATION\"]", tenantId);
        Role role2 = createRole(role2Id, "device-operator", "[\"ORGANIZATION\",\"COUNTRY\",\"REGION\",\"SITE\",\"DEVICE\"]", tenantId);
        ResourceHierarchy org = createResource(organizationId, "QCell Energy", "ORGANIZATION");
        ResourceHierarchy device = createResource(deviceId, "UPS-01", "DEVICE");

        RoleAssignment assignment1 = createAssignment(UUID.randomUUID(), userId, roleId, organizationId);
        assignment1.setRole(role1);
        assignment1.setResource(org);

        RoleAssignment assignment2 = createAssignment(UUID.randomUUID(), userId, role2Id, deviceId);
        assignment2.setRole(role2);
        assignment2.setResource(device);

        List<RoleAssignment> assignments = Arrays.asList(assignment1, assignment2);

        when(roleAssignmentRepository.findByUserIdWithRoleAndResource(eq(userId), eq(tenantId)))
                .thenReturn(assignments);

        List<RoleAssignmentDTO> result = roleAssignmentService.getUserAssignments(userId, tenantId);

        assertThat(result).hasSize(2);
        assertThat(result).extracting(RoleAssignmentDTO::getUserId)
                .containsOnly(userId);
    }

    @Test
    void updateAssignment_shouldUpdateExpirationAndStatus_whenValid() {
        UpdateRoleAssignmentRequest request = UpdateRoleAssignmentRequest.builder()
                .isActive(false)
                .build();

        RoleAssignment existingAssignment = createAssignment(assignmentId, userId, roleId, organizationId);
        RoleAssignment updatedAssignment = createAssignment(assignmentId, userId, roleId, organizationId);
        updatedAssignment.setIsActive(false);

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(roleAssignmentRepository.findByIdAndTenantId(eq(assignmentId), eq(tenantId)))
                .thenReturn(Optional.of(existingAssignment));
        when(roleAssignmentRepository.save(any(RoleAssignment.class))).thenReturn(updatedAssignment);

        RoleAssignmentDTO result = roleAssignmentService.updateAssignment(assignmentId, request, tenantId);

        assertThat(result).isNotNull();
        assertThat(result.getIsActive()).isFalse();

        verify(roleAssignmentRepository).save(any(RoleAssignment.class));
    }

    @Test
    void revokeAssignment_shouldSoftDeleteAssignment_whenExists() {
        RoleAssignment assignment = createAssignment(assignmentId, userId, roleId, organizationId);

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(roleAssignmentRepository.findByIdAndTenantId(eq(assignmentId), eq(tenantId)))
                .thenReturn(Optional.of(assignment));

        roleAssignmentService.revokeAssignment(assignmentId, tenantId);

        ArgumentCaptor<RoleAssignment> captor = ArgumentCaptor.forClass(RoleAssignment.class);
        verify(roleAssignmentRepository).save(captor.capture());

        RoleAssignment revokedAssignment = captor.getValue();
        assertThat(revokedAssignment.getIsDeleted()).isTrue();
    }

    private User createUser(UUID userId) {
        User user = new User();
        user.setUserId(userId);
        user.setTenantId(tenantId);
        return user;
    }

    private Role createRole(UUID roleId, String roleName, String applicableScopes, UUID tenantId) {
        Role role = new Role();
        role.setRoleId(roleId);
        role.setRoleName(roleName);
        role.setApplicableScopes(applicableScopes);
        role.setTenantId(tenantId);
        role.setIsDeleted(false);
        return role;
    }

    private ResourceHierarchy createResource(UUID resourceId, String name, String type) {
        ResourceHierarchy resource = new ResourceHierarchy();
        resource.setResourceId(resourceId);
        resource.setResourceName(name);
        resource.setResourceType(type);
        resource.setTenantId(tenantId);
        resource.setIsDeleted(false);
        return resource;
    }

    private RoleAssignment createAssignment(UUID assignmentId, UUID userId, UUID roleId, UUID resourceId) {
        RoleAssignment assignment = new RoleAssignment();
        assignment.setScopeAssignmentId(assignmentId);
        assignment.setUserId(userId);
        assignment.setRoleId(roleId);
        assignment.setResourceId(resourceId);
        assignment.setTenantId(tenantId);
        assignment.setIsActive(true);
        assignment.setIsDeleted(false);
        return assignment;
    }
}
