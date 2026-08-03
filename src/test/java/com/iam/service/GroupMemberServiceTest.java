package com.iam.service;

import com.iam.dto.AddGroupMemberRequest;
import com.iam.dto.GroupMemberDTO;
import com.iam.entity.Group;
import com.iam.entity.User;
import com.iam.entity.UserGroup;
import com.iam.exception.ResourceAlreadyExistsException;
import com.iam.exception.ResourceNotFoundException;
import com.iam.repository.GroupRepository;
import com.iam.repository.UserGroupRepository;
import com.iam.repository.UserRepository;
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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * qcell
 * unit tests for group member service
 * tests member add/remove operations with tenant isolation
 */
@ExtendWith(MockitoExtension.class)
class GroupMemberServiceTest {

    @Mock
    private UserGroupRepository userGroupRepository;

    @Mock
    private GroupRepository groupRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SecurityContextService securityContextService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private GroupMemberService groupMemberService;

    private UUID tenantId;
    private UUID groupId;
    private UUID userId;
    private String userEmail;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        groupId = UUID.randomUUID();
        userId = UUID.randomUUID();
        userEmail = "test@example.com";

        lenient().when(securityContextService.getCustomerId()).thenReturn(tenantId);
        lenient().when(securityContextService.getUserEmail()).thenReturn(userEmail);
    }

    @Test
    void addMember_shouldAddUserToGroup_whenValidRequest() {
        // given
        AddGroupMemberRequest request = AddGroupMemberRequest.builder()
                .userId(userId)
                .build();

        Group group = createGroup(groupId, "Test Group", tenantId);
        User user = createUser(userId, "member@example.com", "Test User", tenantId);
        UserGroup savedMembership = createUserGroup(UUID.randomUUID(), groupId, userId, tenantId);

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(group));
        when(userRepository.findByIdAndCustomerId(eq(userId), eq(tenantId)))
                .thenReturn(Optional.of(user));
        when(userGroupRepository.isUserInGroup(eq(userId), eq(groupId))).thenReturn(false);
        when(userGroupRepository.save(any(UserGroup.class))).thenReturn(savedMembership);

        // when
        GroupMemberDTO result = groupMemberService.addMember(groupId, request, null);

        // then
        assertThat(result).isNotNull();
        assertThat(result.getGroupId()).isEqualTo(groupId);
        assertThat(result.getUserId()).isEqualTo(userId);
        assertThat(result.getUserEmail()).isEqualTo("member@example.com");
        assertThat(result.getDisplayName()).isEqualTo("Test User");
        assertThat(result.getIsActive()).isTrue();

        verify(groupRepository).findByGroupIdAndTenantId(groupId, tenantId);
        verify(userRepository).findByIdAndCustomerId(userId, tenantId);
        verify(userGroupRepository).isUserInGroup(userId, groupId);
        verify(userGroupRepository).save(any(UserGroup.class));
        verify(auditService).logGroupMemberAdded(eq(tenantId), eq(groupId), eq(userId), eq(userEmail), any());
    }

    @Test
    void addMember_shouldUseProvidedTenantId_whenProvided() {
        // given - simulating service principal (no tenantId in JWT)
        UUID providedTenantId = UUID.randomUUID();
        AddGroupMemberRequest request = AddGroupMemberRequest.builder()
                .userId(userId)
                .build();

        Group group = createGroup(groupId, "Test Group", providedTenantId);
        User user = createUser(userId, "member@example.com", "Test User", providedTenantId);
        UserGroup savedMembership = createUserGroup(UUID.randomUUID(), groupId, userId, providedTenantId);

        when(securityContextService.getCustomerId()).thenReturn(null); // Service principal has no tenantId
        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(providedTenantId)))
                .thenReturn(Optional.of(group));
        when(userRepository.findByIdAndCustomerId(eq(userId), eq(providedTenantId)))
                .thenReturn(Optional.of(user));
        when(userGroupRepository.isUserInGroup(eq(userId), eq(groupId))).thenReturn(false);
        when(userGroupRepository.save(any(UserGroup.class))).thenReturn(savedMembership);

        // when
        GroupMemberDTO result = groupMemberService.addMember(groupId, request, providedTenantId);

        // then
        assertThat(result).isNotNull();
        verify(securityContextService).getCustomerId(); // Should be called to check if service principal
        verify(groupRepository).findByGroupIdAndTenantId(groupId, providedTenantId);
    }




    @Test
    void addMember_shouldThrowException_whenGroupNotFound() {
        // given
        AddGroupMemberRequest request = AddGroupMemberRequest.builder()
                .userId(userId)
                .build();

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.empty());

        // when/then
        assertThatThrownBy(() -> groupMemberService.addMember(groupId, request, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Group not found: " + groupId);

        verify(userRepository, never()).findByIdAndCustomerId(any(), any());
        verify(userGroupRepository, never()).save(any());
        verify(auditService, never()).logGroupMemberAdded(any(), any(), any(), any(), any());
    }

    @Test
    void addMember_shouldThrowException_whenUserNotFound() {
        // given
        AddGroupMemberRequest request = AddGroupMemberRequest.builder()
                .userId(userId)
                .build();

        Group group = createGroup(groupId, "Test Group", tenantId);

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(group));
        when(userRepository.findByIdAndCustomerId(eq(userId), eq(tenantId)))
                .thenReturn(Optional.empty());

        // when/then
        assertThatThrownBy(() -> groupMemberService.addMember(groupId, request, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found: " + userId);

        verify(userGroupRepository, never()).save(any());
        verify(auditService, never()).logGroupMemberAdded(any(), any(), any(), any(), any());
    }

    @Test
    void addMember_shouldThrowException_whenUserAlreadyInGroup() {
        // given
        AddGroupMemberRequest request = AddGroupMemberRequest.builder()
                .userId(userId)
                .build();

        Group group = createGroup(groupId, "Test Group", tenantId);
        User user = createUser(userId, "member@example.com", "Test User", tenantId);

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(group));
        when(userRepository.findByIdAndCustomerId(eq(userId), eq(tenantId)))
                .thenReturn(Optional.of(user));
        when(userGroupRepository.isUserInGroup(eq(userId), eq(groupId))).thenReturn(true);

        // when/then
        assertThatThrownBy(() -> groupMemberService.addMember(groupId, request, null))
                .isInstanceOf(ResourceAlreadyExistsException.class)
                .hasMessageContaining("User is already a member of this group");

        verify(userGroupRepository, never()).save(any());
        verify(auditService, never()).logGroupMemberAdded(any(), any(), any(), any(), any());
    }

    @Test
    void removeMember_shouldSoftDeleteMembership_whenMemberExists() {
        // given
        UserGroup membership = createUserGroup(UUID.randomUUID(), groupId, userId, tenantId);
        Group group = createGroup(groupId, "Test Group", tenantId);
        User user = createUser(userId, "member@example.com", "Test User", tenantId);

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(group));
        when(userRepository.findByIdAndCustomerId(eq(userId), eq(tenantId)))
                .thenReturn(Optional.of(user));
        when(userGroupRepository.findByUserIdAndGroupId(eq(userId), eq(groupId)))
                .thenReturn(Optional.of(membership));

        // when
        groupMemberService.removeMember(groupId, userId, null);

        // then
        ArgumentCaptor<UserGroup> captor = ArgumentCaptor.forClass(UserGroup.class);
        verify(userGroupRepository).save(captor.capture());

        UserGroup deletedMembership = captor.getValue();
        assertThat(deletedMembership.getIsDeleted()).isTrue();
        assertThat(deletedMembership.getDeletedAtUTC()).isNotNull();
        assertThat(deletedMembership.getDeletedBy()).isEqualTo(userEmail);
        assertThat(deletedMembership.getUpdatedBy()).isEqualTo(userEmail);

        verify(auditService).logGroupMemberRemoved(eq(tenantId), eq(groupId), eq(userId), eq(userEmail), any());
    }

    @Test
    void removeMember_shouldThrowException_whenGroupNotFound() {
        // given
        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.empty());

        // when/then
        assertThatThrownBy(() -> groupMemberService.removeMember(groupId, userId, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Group not found: " + groupId);

        verify(userGroupRepository, never()).save(any());
        verify(auditService, never()).logGroupMemberRemoved(any(), any(), any(), any(), any());
    }

    @Test
    void removeMember_shouldThrowException_whenUserNotFound() {
        // given
        Group group = createGroup(groupId, "Test Group", tenantId);

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(group));
        when(userRepository.findByIdAndCustomerId(eq(userId), eq(tenantId)))
                .thenReturn(Optional.empty());

        // when/then
        assertThatThrownBy(() -> groupMemberService.removeMember(groupId, userId, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found: " + userId);

        verify(userGroupRepository, never()).save(any());
        verify(auditService, never()).logGroupMemberRemoved(any(), any(), any(), any(), any());
    }

    @Test
    void removeMember_shouldThrowException_whenMembershipNotFound() {
        // given
        Group group = createGroup(groupId, "Test Group", tenantId);
        User user = createUser(userId, "member@example.com", "Test User", tenantId);

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(group));
        when(userRepository.findByIdAndCustomerId(eq(userId), eq(tenantId)))
                .thenReturn(Optional.of(user));
        when(userGroupRepository.findByUserIdAndGroupId(eq(userId), eq(groupId)))
                .thenReturn(Optional.empty());

        // when/then
        assertThatThrownBy(() -> groupMemberService.removeMember(groupId, userId, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User is not a member of this group");

        verify(userGroupRepository, never()).save(any());
        verify(auditService, never()).logGroupMemberRemoved(any(), any(), any(), any(), any());
    }

    @Test
    void getGroupMembers_shouldReturnMembers_whenMembersExist() {
        // given
        UUID userId1 = UUID.randomUUID();
        UUID userId2 = UUID.randomUUID();

        UserGroup membership1 = createUserGroup(UUID.randomUUID(), groupId, userId1, tenantId);
        UserGroup membership2 = createUserGroup(UUID.randomUUID(), groupId, userId2, tenantId);

        User user1 = createUser(userId1, "user1@example.com", "User One", tenantId);
        User user2 = createUser(userId2, "user2@example.com", "User Two", tenantId);

        Group group = createGroup(groupId, "Test Group", tenantId);

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(group));
        when(userGroupRepository.findActiveByGroupId(eq(groupId)))
                .thenReturn(Arrays.asList(membership1, membership2));
        when(userRepository.findAllByIdIn(anyList()))
                .thenReturn(Arrays.asList(user1, user2));

        // when
        List<GroupMemberDTO> result = groupMemberService.getGroupMembers(groupId, null);

        // then
        assertThat(result).hasSize(2);
        assertThat(result.get(0).getUserEmail()).isEqualTo("user1@example.com");
        assertThat(result.get(0).getDisplayName()).isEqualTo("User One");
        assertThat(result.get(1).getUserEmail()).isEqualTo("user2@example.com");
        assertThat(result.get(1).getDisplayName()).isEqualTo("User Two");

        verify(groupRepository).findByGroupIdAndTenantId(groupId, tenantId);
        verify(userGroupRepository).findActiveByGroupId(groupId);
        verify(userRepository).findAllByIdIn(anyList());
    }

    @Test
    void getGroupMembers_shouldThrowException_whenGroupNotFound() {
        // given
        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.empty());

        // when/then
        assertThatThrownBy(() -> groupMemberService.getGroupMembers(groupId, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Group not found: " + groupId);

        verify(userGroupRepository, never()).findActiveByGroupId(any());
    }

    @Test
    void getGroupMembers_shouldReturnEmptyList_whenNoMembers() {
        // given
        Group group = createGroup(groupId, "Test Group", tenantId);

        when(groupRepository.findByGroupIdAndTenantId(eq(groupId), eq(tenantId)))
                .thenReturn(Optional.of(group));
        when(userGroupRepository.findActiveByGroupId(eq(groupId)))
                .thenReturn(Arrays.asList());

        // when
        List<GroupMemberDTO> result = groupMemberService.getGroupMembers(groupId, null);

        // then
        assertThat(result).isEmpty();
        verify(groupRepository).findByGroupIdAndTenantId(groupId, tenantId);
        verify(userGroupRepository).findActiveByGroupId(groupId);
    }

    // Helper methods
    private Group createGroup(UUID groupId, String groupName, UUID tenantId) {
        return Group.builder()
                .userGroupId(groupId)
                .tenantId(tenantId)
                .groupName(groupName)
                .description("Test description")
                .isActive(true)
                .isDeleted(false)
                .createdAtUTC(LocalDateTime.now())
                .updatedAtUTC(LocalDateTime.now())
                .createdBy(userEmail)
                .updatedBy(userEmail)
                .build();
    }

    private User createUser(UUID userId, String email, String displayName, UUID tenantId) {
        return User.builder()
                .userId(userId)
                .tenantId(tenantId)
                .email(email)
                .displayName(displayName)
                .identityProvider("AzureAD")
                .identityProviderObjectId(UUID.randomUUID())
                .identityProviderSyncStatus("SYNCED")
                .accountEnabled(true)
                .isActive(true)
                .isDeleted(false)
                .createdAtUTC(LocalDateTime.now())
                .updatedAtUTC(LocalDateTime.now())
                .createdBy(userEmail)
                .updatedBy(userEmail)
                .build();
    }

    private UserGroup createUserGroup(UUID membershipId, UUID groupId, UUID userId, UUID tenantId) {
        return UserGroup.builder()
                .userGroupMemberId(membershipId)
                .tenantId(tenantId)
                .userGroupId(groupId)
                .userId(userId)
                .isActive(true)
                .isDeleted(false)
                .createdAtUTC(LocalDateTime.now())
                .updatedAtUTC(LocalDateTime.now())
                .createdBy(userEmail)
                .updatedBy(userEmail)
                .build();
    }
}
