package com.iam.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iam.dto.AssignGroupRoleRequest;
import com.iam.dto.GroupRoleDTO;
import com.iam.entity.*;
import com.iam.exception.ResourceAlreadyExistsException;
import com.iam.exception.ResourceNotFoundException;
import com.iam.repository.GroupRepository;
import com.iam.repository.GroupRoleRepository;
import com.iam.repository.ResourceHierarchyRepository;
import com.iam.repository.RoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * unit tests for GroupRoleService
 * tests group role assignment operations with scope support
 * ADO-20443: Group RBAC integration tests
 */
@ExtendWith(MockitoExtension.class)
class GroupRoleServiceTest {

    @Mock
    private GroupRoleRepository groupRoleRepository;

    @Mock
    private GroupRepository groupRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private ResourceHierarchyRepository resourceHierarchyRepository;

    @Mock
    private SecurityContextService securityContextService;

    @Mock
    private AuditService auditService;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private GroupRoleService groupRoleService;

    private UUID tenantId;
    private UUID groupId;
    private UUID roleId;
    private UUID resourceId;
    private String userEmail;

    @BeforeEach
    void setUp() throws Exception {
        tenantId = UUID.randomUUID();
        groupId = UUID.randomUUID();
        roleId = UUID.randomUUID();
        resourceId = UUID.randomUUID();
        userEmail = "admin@example.com";

        lenient().when(securityContextService.getCustomerId()).thenReturn(tenantId);
        lenient().when(securityContextService.getUserEmail()).thenReturn(userEmail);

        // mock ObjectMapper to parse ApplicableScopes JSON
        lenient().when(objectMapper.readValue(eq("[\"SITE\"]"), any(com.fasterxml.jackson.core.type.TypeReference.class)))
                .thenReturn(Arrays.asList("SITE"));
        lenient().when(objectMapper.readValue(eq("[\"SITE\",\"REGION\"]"), any(com.fasterxml.jackson.core.type.TypeReference.class)))
                .thenReturn(Arrays.asList("SITE", "REGION"));
        lenient().when(objectMapper.readValue(eq("[\"REGION\"]"), any(com.fasterxml.jackson.core.type.TypeReference.class)))
                .thenReturn(Arrays.asList("REGION"));
    }

    @Test
    void assignRoleToGroup_shouldSucceed_whenValidRequest() {
        // given
        AssignGroupRoleRequest request = AssignGroupRoleRequest.builder()
                .roleId(roleId)
                .resourceId(resourceId)
                .assignmentReason("Test assignment")
                .build();

        Group group = createGroup(groupId, "TestGroup", tenantId);
        Role role = createRole(roleId, "TestRole", tenantId, "[\"SITE\",\"REGION\"]");
        ResourceHierarchy resource = createResource(resourceId, "SITE", tenantId);

        when(groupRepository.findByGroupIdAndTenantId(groupId, tenantId)).thenReturn(Optional.of(group));
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        when(resourceHierarchyRepository.findByIdAndTenantId(resourceId, tenantId)).thenReturn(Optional.of(resource));
        when(groupRoleRepository.existsByGroupRoleAndResource(groupId, roleId, resourceId, tenantId)).thenReturn(false);
        when(groupRoleRepository.save(any(GroupRole.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        GroupRoleDTO result = groupRoleService.assignRoleToGroup(groupId, request, tenantId);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getGroupId()).isEqualTo(groupId);
        assertThat(result.getRoleId()).isEqualTo(roleId);
        assertThat(result.getResourceId()).isEqualTo(resourceId);
        assertThat(result.getScopeType()).isEqualTo("SITE");
        assertThat(result.getRoleName()).isEqualTo("TestRole");

        ArgumentCaptor<GroupRole> captor = ArgumentCaptor.forClass(GroupRole.class);
        verify(groupRoleRepository).save(captor.capture());
        GroupRole saved = captor.getValue();
        assertThat(saved.getGroupId()).isEqualTo(groupId);
        assertThat(saved.getRoleId()).isEqualTo(roleId);
        assertThat(saved.getResourceId()).isEqualTo(resourceId);
        assertThat(saved.getScopeType()).isEqualTo("SITE");
        assertThat(saved.getIsActive()).isTrue();
        assertThat(saved.getIsDeleted()).isFalse();

        verify(auditService).logGroupRoleAssignment(eq(tenantId), eq(groupId), eq("TestGroup"),
                eq(roleId), eq("TestRole"), eq(resourceId), anyString(), eq(userEmail), anyString());
    }

    @Test
    void assignRoleToGroup_shouldFail_whenGroupNotFound() {
        // given
        AssignGroupRoleRequest request = AssignGroupRoleRequest.builder()
                .roleId(roleId)
                .resourceId(resourceId)
                .build();

        when(groupRepository.findByGroupIdAndTenantId(groupId, tenantId)).thenReturn(Optional.empty());

        // when/then
        assertThatThrownBy(() -> groupRoleService.assignRoleToGroup(groupId, request, tenantId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Group not found");

        verify(groupRoleRepository, never()).save(any());
    }

    @Test
    void assignRoleToGroup_shouldFail_whenRoleNotFound() {
        // given
        AssignGroupRoleRequest request = AssignGroupRoleRequest.builder()
                .roleId(roleId)
                .resourceId(resourceId)
                .build();

        Group group = createGroup(groupId, "TestGroup", tenantId);

        when(groupRepository.findByGroupIdAndTenantId(groupId, tenantId)).thenReturn(Optional.of(group));
        when(roleRepository.findById(roleId)).thenReturn(Optional.empty());

        // when/then
        assertThatThrownBy(() -> groupRoleService.assignRoleToGroup(groupId, request, tenantId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Role not found");

        verify(groupRoleRepository, never()).save(any());
    }

    @Test
    void assignRoleToGroup_shouldFail_whenResourceNotFound() {
        // given
        AssignGroupRoleRequest request = AssignGroupRoleRequest.builder()
                .roleId(roleId)
                .resourceId(resourceId)
                .build();

        Group group = createGroup(groupId, "TestGroup", tenantId);
        Role role = createRole(roleId, "TestRole", tenantId, "[\"SITE\"]");

        when(groupRepository.findByGroupIdAndTenantId(groupId, tenantId)).thenReturn(Optional.of(group));
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        when(resourceHierarchyRepository.findByIdAndTenantId(resourceId, tenantId)).thenReturn(Optional.empty());

        // when/then
        assertThatThrownBy(() -> groupRoleService.assignRoleToGroup(groupId, request, tenantId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Resource not found");

        verify(groupRoleRepository, never()).save(any());
    }

    @Test
    void assignRoleToGroup_shouldFail_whenRoleNotApplicableToScope() {
        // given
        AssignGroupRoleRequest request = AssignGroupRoleRequest.builder()
                .roleId(roleId)
                .resourceId(resourceId)
                .build();

        Group group = createGroup(groupId, "TestGroup", tenantId);
        Role role = createRole(roleId, "TestRole", tenantId, "[\"REGION\"]"); // only applicable to REGION
        ResourceHierarchy resource = createResource(resourceId, "SITE", tenantId); // but assigning to SITE

        when(groupRepository.findByGroupIdAndTenantId(groupId, tenantId)).thenReturn(Optional.of(group));
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        when(resourceHierarchyRepository.findByIdAndTenantId(resourceId, tenantId)).thenReturn(Optional.of(resource));

        // when/then
        assertThatThrownBy(() -> groupRoleService.assignRoleToGroup(groupId, request, tenantId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be assigned at resource type");

        verify(groupRoleRepository, never()).save(any());
    }

    @Test
    void assignRoleToGroup_shouldFail_whenDuplicateAssignment() {
        // given
        AssignGroupRoleRequest request = AssignGroupRoleRequest.builder()
                .roleId(roleId)
                .resourceId(resourceId)
                .build();

        Group group = createGroup(groupId, "TestGroup", tenantId);
        Role role = createRole(roleId, "TestRole", tenantId, "[\"SITE\"]"); // Accept SITE scope
        ResourceHierarchy resource = createResource(resourceId, "SITE", tenantId);

        when(groupRepository.findByGroupIdAndTenantId(groupId, tenantId)).thenReturn(Optional.of(group));
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        when(resourceHierarchyRepository.findByIdAndTenantId(resourceId, tenantId)).thenReturn(Optional.of(resource));
        when(groupRoleRepository.existsByGroupRoleAndResource(groupId, roleId, resourceId, tenantId)).thenReturn(true);

        // when/then
        assertThatThrownBy(() -> groupRoleService.assignRoleToGroup(groupId, request, tenantId))
                .isInstanceOf(ResourceAlreadyExistsException.class)
                .hasMessageContaining("already assigned");

        verify(groupRoleRepository, never()).save(any());
    }

    @Test
    void getGroupRoles_shouldReturnRoles_whenGroupExists() {
        // given
        Group group = createGroup(groupId, "TestGroup", tenantId);
        Role role1 = createRole(roleId, "Role1", tenantId, "[\"SITE\"]");
        ResourceHierarchy resource1 = createResource(resourceId, "SITE", tenantId);

        GroupRole groupRole = GroupRole.builder()
                .groupRoleId(UUID.randomUUID())
                .groupId(groupId)
                .roleId(roleId)
                .resourceId(resourceId)
                .scopeType("SITE")
                .tenantId(tenantId)
                .isActive(true)
                .isDeleted(false)
                .role(role1)
                .resource(resource1)
                .createdBy(userEmail)
                .updatedBy(userEmail)
                .build();

        when(groupRepository.findByGroupIdAndTenantId(groupId, tenantId)).thenReturn(Optional.of(group));
        when(groupRoleRepository.findActiveByGroupId(groupId, tenantId))
                .thenReturn(List.of(groupRole));

        // when
        List<GroupRoleDTO> result = groupRoleService.getGroupRoles(groupId, tenantId);

        // then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getGroupId()).isEqualTo(groupId);
        assertThat(result.get(0).getRoleId()).isEqualTo(roleId);
        assertThat(result.get(0).getRoleName()).isEqualTo("Role1");
    }

    @Test
    void unassignRoleFromGroup_shouldSoftDelete_whenAssignmentExists() {
        // given
        UUID groupRoleId = UUID.randomUUID();
        GroupRole groupRole = GroupRole.builder()
                .groupRoleId(groupRoleId)
                .groupId(groupId)
                .roleId(roleId)
                .resourceId(resourceId)
                .tenantId(tenantId)
                .isDeleted(false)
                .createdBy(userEmail)
                .updatedBy(userEmail)
                .build();

        Role role = createRole(roleId, "TestRole", tenantId, "[\"SITE\"]");
        ResourceHierarchy resource = createResource(resourceId, "SITE", tenantId);
        groupRole.setRole(role);
        groupRole.setResource(resource);

        when(groupRoleRepository.findByGroupRoleAndResource(groupId, roleId, resourceId, tenantId))
                .thenReturn(Optional.of(groupRole));

        // when
        groupRoleService.unassignRoleFromGroup(groupId, roleId, resourceId, tenantId);

        // then
        ArgumentCaptor<GroupRole> captor = ArgumentCaptor.forClass(GroupRole.class);
        verify(groupRoleRepository).save(captor.capture());
        GroupRole saved = captor.getValue();
        assertThat(saved.getIsDeleted()).isTrue();
        assertThat(saved.getDeletedBy()).isEqualTo(userEmail);

        verify(auditService).logGroupRoleRemoval(eq(tenantId), eq(groupId), anyString(),
                eq(roleId), eq("TestRole"), eq(resourceId), anyString(), eq(userEmail), anyString());
    }

    @Test
    void unassignRoleFromGroup_shouldFail_whenAssignmentNotFound() {
        // given
        when(groupRoleRepository.findByGroupRoleAndResource(groupId, roleId, resourceId, tenantId))
                .thenReturn(Optional.empty());

        // when/then
        assertThatThrownBy(() -> groupRoleService.unassignRoleFromGroup(groupId, roleId, resourceId, tenantId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("not found");

        verify(groupRoleRepository, never()).save(any());
    }

    // Helper methods
    private Group createGroup(UUID id, String name, UUID tenantId) {
        return Group.builder()
                .userGroupId(id)
                .groupName(name)
                .tenantId(tenantId)
                .isActive(true)
                .build();
    }

    private Role createRole(UUID id, String name, UUID tenantId, String scopes) {
        return Role.builder()
                .roleId(id)
                .roleName(name)
                .tenantId(tenantId)
                .applicableScopes(scopes)
                .build();
    }

    private ResourceHierarchy createResource(UUID id, String type, UUID tenantId) {
        return ResourceHierarchy.builder()
                .resourceId(id)
                .resourceType(type)
                .resourceName("Test " + type)
                .tenantId(tenantId)
                .build();
    }
}

