package com.iam.service;

import com.iam.dto.CreateGroupRequest;
import com.iam.dto.GroupDTO;
import com.iam.dto.UpdateGroupRequest;
import com.iam.entity.Group;
import com.iam.exception.ResourceAlreadyExistsException;
import com.iam.exception.ResourceNotFoundException;
import com.iam.repository.GroupRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

/**
 * qcell
 * unit tests for group service
 * tests group crud operations with tenant isolation
 */
@ExtendWith(MockitoExtension.class)
class GroupServiceTest {

    @Mock
    private GroupRepository groupRepository;

    @Mock
    private SecurityContextService securityContextService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private GroupService groupService;

    private UUID tenantId;
    private UUID groupId;
    private String userEmail;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        groupId = UUID.randomUUID();
        userEmail = "test@example.com";

        lenient().when(securityContextService.getCustomerId()).thenReturn(tenantId);
        lenient().when(securityContextService.getUserEmail()).thenReturn(userEmail);
    }

    @Test
    void createGroup_shouldCreateGroup_whenValidRequest() {
        // given
        CreateGroupRequest request = CreateGroupRequest.builder()
                .groupName("Administrators")
                .description("System administrators group")
                .build();

        Group savedGroup = createGroup(groupId, "Administrators", "System administrators group", tenantId);

        when(groupRepository.existsByGroupNameAndTenantId(eq("Administrators"), eq(tenantId))).thenReturn(false);
        when(groupRepository.save(any(Group.class))).thenReturn(savedGroup);

        // when
        GroupDTO result = groupService.createGroup(request, null);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getGroupId()).isEqualTo(groupId);
        assertThat(result.getGroupName()).isEqualTo("Administrators");
        assertThat(result.getDescription()).isEqualTo("System administrators group");
        assertThat(result.getTenantId()).isEqualTo(tenantId);
        assertThat(result.getIsActive()).isTrue();

        verify(groupRepository).existsByGroupNameAndTenantId("Administrators", tenantId);
        verify(groupRepository).save(any(Group.class));
        verify(auditService).logGroupCreation(eq(tenantId), eq(groupId), eq(userEmail), any());
    }

    @Test
    void createGroup_shouldUseProvidedTenantId_whenProvided() {
        // given - simulating service principal (no tenantId in JWT)
        UUID providedTenantId = UUID.randomUUID();
        CreateGroupRequest request = CreateGroupRequest.builder()
                .groupName("Test Group")
                .description("Test description")
                .build();

        Group savedGroup = createGroup(groupId, "Test Group", "Test description", providedTenantId);

        when(securityContextService.getCustomerId()).thenReturn(null); // Service principal has no tenantId
        when(groupRepository.existsByGroupNameAndTenantId(eq("Test Group"), eq(providedTenantId))).thenReturn(false);
        when(groupRepository.save(any(Group.class))).thenReturn(savedGroup);

        // when
        GroupDTO result = groupService.createGroup(request, providedTenantId);

        // then
        assertThat(result.getTenantId()).isEqualTo(providedTenantId);
        verify(securityContextService).getCustomerId(); // Should be called to check if service principal
        verify(groupRepository).existsByGroupNameAndTenantId("Test Group", providedTenantId);
    }

    @Test
    void createGroup_shouldThrowException_whenGroupNameAlreadyExists() {
        // given
        CreateGroupRequest request = CreateGroupRequest.builder()
                .groupName("Duplicate Group")
                .description("Test description")
                .build();

        when(groupRepository.existsByGroupNameAndTenantId(eq("Duplicate Group"), eq(tenantId))).thenReturn(true);

        // when/then
        assertThatThrownBy(() -> groupService.createGroup(request, null))
                .isInstanceOf(ResourceAlreadyExistsException.class)
                .hasMessageContaining("Group already exists: Duplicate Group");

        verify(groupRepository).existsByGroupNameAndTenantId("Duplicate Group", tenantId);
        verify(groupRepository, never()).save(any());
        verify(auditService, never()).logGroupCreation(any(), any(), any(), any());
    }

    @Test
    void createGroup_shouldThrowException_whenTenantIdNotProvided_andNotInJWT() {
        // given
        CreateGroupRequest request = CreateGroupRequest.builder()
                .groupName("Test Group")
                .description("Test description")
                .build();

        when(securityContextService.getCustomerId()).thenReturn(null);

        // when/then
        assertThatThrownBy(() -> groupService.createGroup(request, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tenantId is required");

        verify(groupRepository, never()).save(any());
    }

    @Test
    void getAllGroups_shouldReturnActiveGroups_whenActiveOnlyTrue() {
        // given
        List<Group> activeGroups = Arrays.asList(
                createGroup(UUID.randomUUID(), "Group1", "Description1", tenantId),
                createGroup(UUID.randomUUID(), "Group2", "Description2", tenantId)
        );

        when(groupRepository.findActiveByTenantId(eq(tenantId))).thenReturn(activeGroups);

        // when
        List<GroupDTO> result = groupService.getAllGroups(null, true);

        // then
        assertThat(result).hasSize(2);
        assertThat(result).extracting(GroupDTO::getGroupName)
                .containsExactlyInAnyOrder("Group1", "Group2");
        verify(groupRepository).findActiveByTenantId(tenantId);
        verify(groupRepository, never()).findAllByTenantId(any());
    }

    @Test
    void getAllGroups_shouldReturnAllGroups_whenActiveOnlyFalse() {
        // given
        List<Group> allGroups = Arrays.asList(
                createGroup(UUID.randomUUID(), "Group1", "Description1", tenantId),
                createGroup(UUID.randomUUID(), "Group2", "Description2", tenantId),
                createDeletedGroup(UUID.randomUUID(), "Group3", "Description3", tenantId)
        );

        when(groupRepository.findAllByTenantId(eq(tenantId))).thenReturn(allGroups);

        // when
        List<GroupDTO> result = groupService.getAllGroups(null, false);

        // then
        assertThat(result).hasSize(3);
        assertThat(result).extracting(GroupDTO::getGroupName)
                .containsExactlyInAnyOrder("Group1", "Group2", "Group3");
        verify(groupRepository).findAllByTenantId(tenantId);
        verify(groupRepository, never()).findActiveByTenantId(any());
    }

    @Test
    void getGroupById_shouldReturnGroup_whenGroupExists() {
        // given
        Group group = createGroup(groupId, "Test Group", "Test description", tenantId);

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(group));

        // when
        GroupDTO result = groupService.getGroupById(groupId, null);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getGroupId()).isEqualTo(groupId);
        assertThat(result.getGroupName()).isEqualTo("Test Group");
        assertThat(result.getTenantId()).isEqualTo(tenantId);
        verify(groupRepository).findByGroupIdAndTenantId(groupId, tenantId);
    }

    @Test
    void getGroupById_shouldThrowException_whenGroupNotFound() {
        // given
        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.empty());

        // when/then
        assertThatThrownBy(() -> groupService.getGroupById(groupId, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Group not found: " + groupId);

        verify(groupRepository).findByGroupIdAndTenantId(groupId, tenantId);
    }

    @Test
    void updateGroup_shouldUpdateGroupName_whenValidNewName() {
        // given
        Group existingGroup = createGroup(groupId, "Old Name", "Old description", tenantId);
        UpdateGroupRequest request = UpdateGroupRequest.builder()
                .groupName("New Name")
                .build();

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(existingGroup));
        when(groupRepository.existsByGroupNameAndTenantId(eq("New Name"), eq(tenantId))).thenReturn(false);
        when(groupRepository.save(any(Group.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        GroupDTO result = groupService.updateGroup(groupId, request, null);

        // then
        assertThat(result.getGroupName()).isEqualTo("New Name");
        assertThat(result.getUpdatedBy()).isEqualTo(userEmail);
        verify(groupRepository).save(any(Group.class));
        verify(auditService).logGroupUpdate(eq(tenantId), eq(groupId), eq(userEmail), any());
    }

    @Test
    void updateGroup_shouldUpdateDescription_whenProvided() {
        // given
        Group existingGroup = createGroup(groupId, "Test Group", "Old description", tenantId);
        UpdateGroupRequest request = UpdateGroupRequest.builder()
                .description("New description")
                .build();

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(existingGroup));
        when(groupRepository.save(any(Group.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        GroupDTO result = groupService.updateGroup(groupId, request, null);

        // then
        assertThat(result.getDescription()).isEqualTo("New description");
        assertThat(result.getGroupName()).isEqualTo("Test Group"); // unchanged
        verify(groupRepository).save(any(Group.class));
    }

    @Test
    void updateGroup_shouldUpdateIsActive_whenProvided() {
        // given
        Group existingGroup = createGroup(groupId, "Test Group", "Description", tenantId);
        UpdateGroupRequest request = UpdateGroupRequest.builder()
                .isActive(false)
                .build();

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(existingGroup));
        when(groupRepository.save(any(Group.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        GroupDTO result = groupService.updateGroup(groupId, request, null);

        // then
        assertThat(result.getIsActive()).isFalse();
        verify(groupRepository).save(any(Group.class));
    }

    @Test
    void updateGroup_shouldThrowException_whenGroupNotFound() {
        // given
        UpdateGroupRequest request = UpdateGroupRequest.builder()
                .groupName("New Name")
                .build();

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.empty());

        // when/then
        assertThatThrownBy(() -> groupService.updateGroup(groupId, request, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Group not found: " + groupId);

        verify(groupRepository, never()).save(any());
        verify(auditService, never()).logGroupUpdate(any(), any(), any(), any());
    }

    @Test
    void updateGroup_shouldThrowException_whenNewNameAlreadyExists() {
        // given
        Group existingGroup = createGroup(groupId, "Old Name", "Description", tenantId);
        UpdateGroupRequest request = UpdateGroupRequest.builder()
                .groupName("Existing Name")
                .build();

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(existingGroup));
        when(groupRepository.existsByGroupNameAndTenantId(eq("Existing Name"), eq(tenantId)))
                .thenReturn(true);

        // when/then
        assertThatThrownBy(() -> groupService.updateGroup(groupId, request, null))
                .isInstanceOf(ResourceAlreadyExistsException.class)
                .hasMessageContaining("Group name already exists: Existing Name");

        verify(groupRepository, never()).save(any());
    }

    @Test
    void deleteGroup_shouldSoftDeleteGroup_whenGroupExists() {
        // given
        Group group = createGroup(groupId, "Test Group", "Description", tenantId);

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(group));

        // when
        groupService.deleteGroup(groupId, null);

        // then
        ArgumentCaptor<Group> captor = ArgumentCaptor.forClass(Group.class);
        verify(groupRepository).save(captor.capture());

        Group deletedGroup = captor.getValue();
        assertThat(deletedGroup.getIsDeleted()).isTrue();
        assertThat(deletedGroup.getDeletedAtUTC()).isNotNull();
        assertThat(deletedGroup.getDeletedBy()).isEqualTo(userEmail);
        verify(auditService).logGroupDeletion(eq(tenantId), eq(groupId), eq(userEmail), any());
    }

    @Test
    void deleteGroup_shouldThrowException_whenGroupNotFound() {
        // given
        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.empty());

        // when/then
        assertThatThrownBy(() -> groupService.deleteGroup(groupId, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Group not found: " + groupId);

        verify(groupRepository, never()).save(any());
        verify(auditService, never()).logGroupDeletion(any(), any(), any(), any());
    }

    @Test
    void deleteGroup_shouldUseSystemUser_whenUserEmailNotAvailable() {
        // given
        Group group = createGroup(groupId, "Test Group", "Description", tenantId);

        when(securityContextService.getUserEmail()).thenReturn(null);
        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(group));

        // when
        groupService.deleteGroup(groupId, null);

        // then
        ArgumentCaptor<Group> captor = ArgumentCaptor.forClass(Group.class);
        verify(groupRepository).save(captor.capture());

        Group deletedGroup = captor.getValue();
        assertThat(deletedGroup.getDeletedBy()).isEqualTo("system");
        verify(auditService).logGroupDeletion(eq(tenantId), eq(groupId), eq("system"), any());
    }

    // helper methods
    private Group createGroup(UUID id, String name, String description, UUID tenantId) {
        LocalDateTime now = LocalDateTime.now();
        return Group.builder()
                .userGroupId(id)
                .tenantId(tenantId)
                .groupName(name)
                .description(description)
                .isActive(true)
                .isDeleted(false)
                .createdAtUTC(now)
                .updatedAtUTC(now)
                .createdBy(userEmail)
                .updatedBy(userEmail)
                .build();
    }

    private Group createDeletedGroup(UUID id, String name, String description, UUID tenantId) {
        LocalDateTime now = LocalDateTime.now();
        return Group.builder()
                .userGroupId(id)
                .tenantId(tenantId)
                .groupName(name)
                .description(description)
                .isActive(false)
                .isDeleted(true)
                .deletedAtUTC(now)
                .deletedBy(userEmail)
                .createdAtUTC(now)
                .updatedAtUTC(now)
                .createdBy(userEmail)
                .updatedBy(userEmail)
                .build();
    }
}


