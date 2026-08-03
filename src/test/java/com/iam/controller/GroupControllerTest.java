package com.iam.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iam.dto.AddGroupMemberRequest;
import com.iam.dto.CreateGroupRequest;
import com.iam.dto.GroupDTO;
import com.iam.dto.GroupMemberDTO;
import com.iam.dto.UpdateGroupRequest;
import com.iam.exception.ResourceAlreadyExistsException;
import com.iam.exception.ResourceNotFoundException;
import com.iam.service.GroupMemberService;
import com.iam.service.GroupRoleService;
import com.iam.service.GroupService;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * qcell
 * unit tests for group controller
 * tests group rest api endpoints with permission checks
 */
@WebMvcTest(GroupController.class)
@ActiveProfiles("test")
@Import({RoleAuthorizationAspect.class, PermissionCheckAspect.class})
@EnableAspectJAutoProxy
class GroupControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private GroupService groupService;

    @MockBean
    private GroupMemberService groupMemberService;

    @MockBean
    private GroupRoleService groupRoleService;

    @MockBean
    private PermissionService permissionService;

    private UUID tenantId;
    private UUID groupId;
    private UUID userId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        groupId = UUID.randomUUID();
        userId = UUID.randomUUID();

        // mock permission service to return all group permissions (for tests with roles)
        // individual permission-based tests will override this mock
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList(
                "iam.group.read", "iam.group.create", "iam.group.update", "iam.group.delete",
                "iam.group.list", "iam.group.member.add", "iam.group.member.remove", "iam.group.member.list"
        ));
    }

    @Test
    @WithMockUser(authorities = {"group.read"})
    void getAllGroups_shouldReturnGroups_whenActiveOnly() throws Exception {
        // given
        List<GroupDTO> groups = Arrays.asList(
                createGroupDTO(UUID.randomUUID(), "Group1", "Description1"),
                createGroupDTO(UUID.randomUUID(), "Group2", "Description2")
        );

        when(groupService.getAllGroups(eq(tenantId), eq(true))).thenReturn(groups);

        // when/then
        mockMvc.perform(get("/groups")
                .param("tenantId", tenantId.toString())
                .param("activeOnly", "true")
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].groupName").value("Group1"))
                .andExpect(jsonPath("$[1].groupName").value("Group2"));
    }

    @Test
    @WithMockUser(authorities = {"group.read"})
    void getGroupById_shouldReturnGroup_whenGroupExists() throws Exception {
        // given
        GroupDTO group = createGroupDTO(groupId, "Test Group", "Test description");

        when(groupService.getGroupById(eq(groupId), eq(tenantId))).thenReturn(group);

        // when/then
        mockMvc.perform(get("/groups/{groupId}", groupId)
                .param("tenantId", tenantId.toString())
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupId").value(groupId.toString()))
                .andExpect(jsonPath("$.groupName").value("Test Group"))
                .andExpect(jsonPath("$.description").value("Test description"));
    }

    @Test
    @WithMockUser(authorities = {"group.read"})
    void getGroupById_shouldReturn404_whenGroupNotFound() throws Exception {
        // given
        when(groupService.getGroupById(eq(groupId), eq(tenantId)))
                .thenThrow(new ResourceNotFoundException("Group not found: " + groupId));

        // when/then
        mockMvc.perform(get("/groups/{groupId}", groupId)
                .param("tenantId", tenantId.toString())
                .with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Group not found: " + groupId));
    }

    @Test
    @WithMockUser(authorities = {"group.write"})
    void createGroup_shouldReturnCreated_whenValidRequest() throws Exception {
        // given
        CreateGroupRequest request = CreateGroupRequest.builder()
                .groupName("New Group")
                .description("New group description")
                .build();

        GroupDTO created = createGroupDTO(groupId, "New Group", "New group description");

        when(groupService.createGroup(any(CreateGroupRequest.class), eq(tenantId))).thenReturn(created);

        // when/then
        mockMvc.perform(post("/groups")
                .param("tenantId", tenantId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.groupId").value(groupId.toString()))
                .andExpect(jsonPath("$.groupName").value("New Group"))
                .andExpect(jsonPath("$.description").value("New group description"));
    }

    @Test
    @WithMockUser(authorities = {"group.write"})
    void createGroup_shouldReturn400_whenDuplicateGroupName() throws Exception {
        // given
        CreateGroupRequest request = CreateGroupRequest.builder()
                .groupName("Duplicate Group")
                .description("Test description")
                .build();

        when(groupService.createGroup(any(CreateGroupRequest.class), any()))
                .thenThrow(new ResourceAlreadyExistsException("Group already exists: Duplicate Group"));

        // when/then
        mockMvc.perform(post("/groups")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.message").value("Group already exists: Duplicate Group"));
    }

    @Test
    @WithMockUser(authorities = {"group.write"})
    void updateGroup_shouldReturnUpdated_whenValidRequest() throws Exception {
        // given
        UpdateGroupRequest request = UpdateGroupRequest.builder()
                .groupName("Updated Name")
                .description("Updated description")
                .build();

        GroupDTO updated = createGroupDTO(groupId, "Updated Name", "Updated description");

        when(groupService.updateGroup(eq(groupId), any(UpdateGroupRequest.class), eq(tenantId)))
                .thenReturn(updated);

        // when/then
        mockMvc.perform(put("/groups/{groupId}", groupId)
                .param("tenantId", tenantId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupName").value("Updated Name"))
                .andExpect(jsonPath("$.description").value("Updated description"));
    }

    @Test
    @WithMockUser(authorities = {"group.write"})
    void updateGroup_shouldReturn404_whenGroupNotFound() throws Exception {
        // given
        UpdateGroupRequest request = UpdateGroupRequest.builder()
                .groupName("Updated Name")
                .build();

        when(groupService.updateGroup(eq(groupId), any(UpdateGroupRequest.class), any()))
                .thenThrow(new ResourceNotFoundException("Group not found: " + groupId));

        // when/then
        mockMvc.perform(put("/groups/{groupId}", groupId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(authorities = {"group.admin"})
    void deleteGroup_shouldReturnNoContent_whenGroupExists() throws Exception {
        // when/then
        mockMvc.perform(delete("/groups/{groupId}", groupId)
                .param("tenantId", tenantId.toString())
                .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(authorities = {"group.admin"})
    void deleteGroup_shouldReturn404_whenGroupNotFound() throws Exception {
        // given
        doThrow(new ResourceNotFoundException("Group not found: " + groupId))
                .when(groupService).deleteGroup(eq(groupId), eq(tenantId));

        // when/then
        mockMvc.perform(delete("/groups/{groupId}", groupId)
                .param("tenantId", tenantId.toString())
                .with(csrf()))
                .andExpect(status().isNotFound());
    }

    // Member management tests
    @Test
    @WithMockUser(authorities = {"group.read"})
    void getGroupMembers_shouldReturnMembers_whenMembersExist() throws Exception {
        // given
        List<GroupMemberDTO> members = Arrays.asList(
                createGroupMemberDTO(UUID.randomUUID(), groupId, userId, "user1@example.com", "User One"),
                createGroupMemberDTO(UUID.randomUUID(), groupId, UUID.randomUUID(), "user2@example.com", "User Two")
        );

        when(groupMemberService.getGroupMembers(eq(groupId), eq(tenantId))).thenReturn(members);

        // when/then
        mockMvc.perform(get("/groups/{groupId}/members", groupId)
                .param("tenantId", tenantId.toString())
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].userEmail").value("user1@example.com"))
                .andExpect(jsonPath("$[1].userEmail").value("user2@example.com"));
    }

    @Test
    @WithMockUser(authorities = {"group.write"})
    void addGroupMember_shouldReturnCreated_whenValidRequest() throws Exception {
        // given
        AddGroupMemberRequest request = AddGroupMemberRequest.builder()
                .userId(userId)
                .build();

        GroupMemberDTO member = createGroupMemberDTO(UUID.randomUUID(), groupId, userId,
                "member@example.com", "Test Member");

        when(groupMemberService.addMember(eq(groupId), any(AddGroupMemberRequest.class), eq(tenantId)))
                .thenReturn(member);

        // when/then
        mockMvc.perform(post("/groups/{groupId}/members", groupId)
                .param("tenantId", tenantId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.groupId").value(groupId.toString()))
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.userEmail").value("member@example.com"));
    }

    @Test
    @WithMockUser(authorities = {"group.write"})
    void addGroupMember_shouldReturn404_whenGroupNotFound() throws Exception {
        // given
        AddGroupMemberRequest request = AddGroupMemberRequest.builder()
                .userId(userId)
                .build();

        when(groupMemberService.addMember(eq(groupId), any(AddGroupMemberRequest.class), any()))
                .thenThrow(new ResourceNotFoundException("Group not found: " + groupId));

        // when/then
        mockMvc.perform(post("/groups/{groupId}/members", groupId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(authorities = {"group.write"})
    void addGroupMember_shouldReturn400_whenUserAlreadyInGroup() throws Exception {
        // given
        AddGroupMemberRequest request = AddGroupMemberRequest.builder()
                .userId(userId)
                .build();

        when(groupMemberService.addMember(eq(groupId), any(AddGroupMemberRequest.class), any()))
                .thenThrow(new ResourceAlreadyExistsException("User is already a member of this group"));

        // when/then
        mockMvc.perform(post("/groups/{groupId}/members", groupId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(authorities = {"group.write"})
    void removeGroupMember_shouldReturnNoContent_whenMemberExists() throws Exception {
        // when/then
        mockMvc.perform(delete("/groups/{groupId}/members/{userId}", groupId, userId)
                .param("tenantId", tenantId.toString())
                .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(authorities = {"group.write"})
    void removeGroupMember_shouldReturn404_whenMembershipNotFound() throws Exception {
        // given
        doThrow(new ResourceNotFoundException("User is not a member of this group"))
                .when(groupMemberService).removeMember(eq(groupId), eq(userId), eq(tenantId));

        // when/then
        mockMvc.perform(delete("/groups/{groupId}/members/{userId}", groupId, userId)
                .param("tenantId", tenantId.toString())
                .with(csrf()))
                .andExpect(status().isNotFound());
    }

    // ========================================
    // Permission-Based Authorization Tests
    // ========================================

    @Test
    @WithMockUser(authorities = {})  // No JWT roles (regular user)
    void getAllGroups_shouldSucceed_whenUserHasPermission() throws Exception {
        // given - user has no JWT roles but has permission from database
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList("iam.group.list"));

        List<GroupDTO> groups = Arrays.asList(
                createGroupDTO(UUID.randomUUID(), "Group1", "Description1")
        );
        when(groupService.getAllGroups(eq(tenantId), eq(true))).thenReturn(groups);

        // when/then - should succeed via permission-based authorization
        mockMvc.perform(get("/groups")
                .param("tenantId", tenantId.toString())
                .param("activeOnly", "true")
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void createGroup_shouldSucceed_whenUserHasPermission() throws Exception {
        // given - user has permission from database
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList("iam.group.create"));

        CreateGroupRequest request = new CreateGroupRequest("New Group", "Description");
        GroupDTO createdGroup = createGroupDTO(groupId, "New Group", "Description");

        when(groupService.createGroup(any(CreateGroupRequest.class), eq(tenantId))).thenReturn(createdGroup);

        // when/then
        mockMvc.perform(post("/groups")
                .param("tenantId", tenantId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.groupName").value("New Group"));
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void updateGroup_shouldSucceed_whenUserHasPermission() throws Exception {
        // given
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList("iam.group.update"));

        UpdateGroupRequest request = new UpdateGroupRequest();
        request.setGroupName("Updated Group");
        GroupDTO updatedGroup = createGroupDTO(groupId, "Updated Group", "Updated description");

        when(groupService.updateGroup(eq(groupId), any(UpdateGroupRequest.class), eq(tenantId)))
                .thenReturn(updatedGroup);

        // when/then
        mockMvc.perform(put("/groups/{groupId}", groupId)
                .param("tenantId", tenantId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupName").value("Updated Group"));
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void deleteGroup_shouldSucceed_whenUserHasPermission() throws Exception {
        // given
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList("iam.group.delete"));

        // when/then
        mockMvc.perform(delete("/groups/{groupId}", groupId)
                .param("tenantId", tenantId.toString())
                .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void addGroupMember_shouldSucceed_whenUserHasPermission() throws Exception {
        // given
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList("iam.group.member.add"));

        AddGroupMemberRequest request = new AddGroupMemberRequest(userId);
        GroupMemberDTO member = createGroupMemberDTO(
                UUID.randomUUID(), groupId, userId,
                "user@example.com", "Test User"
        );

        when(groupMemberService.addMember(eq(groupId), any(AddGroupMemberRequest.class), eq(tenantId)))
                .thenReturn(member);

        // when/then
        mockMvc.perform(post("/groups/{groupId}/members", groupId)
                .param("tenantId", tenantId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userEmail").value("user@example.com"));
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void removeGroupMember_shouldSucceed_whenUserHasPermission() throws Exception {
        // given
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList("iam.group.member.remove"));

        // when/then
        mockMvc.perform(delete("/groups/{groupId}/members/{userId}", groupId, userId)
                .param("tenantId", tenantId.toString())
                .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void getGroupMembers_shouldSucceed_whenUserHasPermission() throws Exception {
        // given
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList("iam.group.member.list"));

        List<GroupMemberDTO> members = Arrays.asList(
                createGroupMemberDTO(UUID.randomUUID(), groupId, userId,
                        "user1@example.com", "User 1")
        );
        when(groupMemberService.getGroupMembers(eq(groupId), eq(tenantId))).thenReturn(members);

        // when/then
        mockMvc.perform(get("/groups/{groupId}/members", groupId)
                .param("tenantId", tenantId.toString())
                .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    // ========================================
    // Negative Authorization Tests
    // ========================================

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void getAllGroups_shouldDeny_whenUserHasNoRolesAndNoPermissions() throws Exception {
        // given - user has no JWT roles and no permissions in database
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList());

        // when/then - should be denied with 403 Forbidden
        mockMvc.perform(get("/groups")
                .param("tenantId", tenantId.toString())
                .param("activeOnly", "true")
                .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void createGroup_shouldDeny_whenUserHasNoRolesAndNoPermissions() throws Exception {
        // given - user has no JWT roles and no permissions in database
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList());

        CreateGroupRequest request = new CreateGroupRequest("New Group", "Description");

        // when/then - should be denied with 403 Forbidden
        mockMvc.perform(post("/groups")
                .param("tenantId", tenantId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void updateGroup_shouldDeny_whenUserHasNoRolesAndNoPermissions() throws Exception {
        // given - user has no JWT roles and no permissions in database
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList());

        UpdateGroupRequest request = new UpdateGroupRequest();
        request.setGroupName("Updated Group");

        // when/then - should be denied with 403 Forbidden
        mockMvc.perform(put("/groups/{groupId}", groupId)
                .param("tenantId", tenantId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = {})  // No JWT roles
    void deleteGroup_shouldDeny_whenUserHasNoRolesAndNoPermissions() throws Exception {
        // given - user has no JWT roles and no permissions in database
        when(permissionService.getUserPermissions(any())).thenReturn(Arrays.asList());

        // when/then - should be denied with 403 Forbidden
        mockMvc.perform(delete("/groups/{groupId}", groupId)
                .param("tenantId", tenantId.toString())
                .with(csrf()))
                .andExpect(status().isForbidden());
    }

    // helper methods
    private GroupDTO createGroupDTO(UUID id, String name, String description) {
        return GroupDTO.builder()
                .groupId(id)
                .tenantId(tenantId)
                .groupName(name)
                .description(description)
                .isActive(true)
                .createdAtUTC(LocalDateTime.now())
                .updatedAtUTC(LocalDateTime.now())
                .createdBy("test@example.com")
                .updatedBy("test@example.com")
                .build();
    }

    private GroupMemberDTO createGroupMemberDTO(UUID membershipId, UUID groupId, UUID userId,
                                                 String email, String displayName) {
        return GroupMemberDTO.builder()
                .membershipId(membershipId)
                .groupId(groupId)
                .userId(userId)
                .userEmail(email)
                .displayName(displayName)
                .isActive(true)
                .createdAtUTC(LocalDateTime.now())
                .createdBy("test@example.com")
                .build();
    }
}


