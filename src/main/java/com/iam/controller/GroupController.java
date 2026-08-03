package com.iam.controller;

import com.iam.dto.AddGroupMemberRequest;
import com.iam.dto.AssignGroupRoleRequest;
import com.iam.dto.CreateGroupRequest;
import com.iam.dto.GroupDTO;
import com.iam.dto.GroupMemberDTO;
import com.iam.dto.GroupRoleDTO;
import com.iam.dto.UpdateGroupRequest;
import com.iam.service.GroupMemberService;
import com.iam.service.GroupRoleService;
import com.iam.service.GroupService;
import com.qcell.iam.security.annotation.RequirePermission;
import com.qcell.iam.security.annotation.RequireRole;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * qcell
 * rest controller for group management operations
 * provides endpoints for group-based access control (gbac)
 */
@RestController
@RequestMapping("/groups")
@RequiredArgsConstructor
@Slf4j
public class GroupController {

    private final GroupService groupService;
    private final GroupMemberService groupMemberService;
    private final GroupRoleService groupRoleService;

    /**
     * get all groups for a tenant
     * requires group.read role (for service principals) or iam.group.list permission (for users)
     *
     * @param tenantId tenant id (optional - extracted from JWT if not provided)
     * @param activeOnly if true, return only active groups (default: true)
     * @return list of groups
     */
    @GetMapping
    @RequireRole({"group.read", "group.write", "group.admin"})
    @RequirePermission("iam.group.list")
    public ResponseEntity<List<GroupDTO>> getAllGroups(
            @RequestParam(required = false) UUID tenantId,
            @RequestParam(defaultValue = "true") boolean activeOnly) {
        log.info(activeOnly ? "Getting all active groups for tenantId: {}" : "Getting all groups for tenantId: {}", tenantId);
        List<GroupDTO> groups = groupService.getAllGroups(tenantId, activeOnly);
        return ResponseEntity.ok(groups);
    }

    /**
     * get group by id
     * requires group.read role (for service principals) or iam.group.read permission (for users)
     *
     * @param groupId group id
     * @param tenantId tenant id (optional - extracted from JWT if not provided)
     * @return group details
     */
    @GetMapping("/{groupId}")
    @RequireRole({"group.read", "group.write", "group.admin"})
    @RequirePermission("iam.group.read")
    public ResponseEntity<GroupDTO> getGroupById(
            @PathVariable UUID groupId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Getting group: {} for tenantId: {}", groupId, tenantId);
        GroupDTO group = groupService.getGroupById(groupId, tenantId);
        return ResponseEntity.ok(group);
    }

    /**
     * create a new group
     * requires group.write role (for service principals) or iam.group.create permission (for users)
     *
     * @param request group creation request with name and description
     * @param tenantId tenant id (optional - extracted from JWT if not provided)
     * @return created group with generated id and timestamps
     */
    @PostMapping
    @RequireRole({"group.write", "group.admin"})
    @RequirePermission("iam.group.create")
    public ResponseEntity<GroupDTO> createGroup(
            @Valid @RequestBody CreateGroupRequest request,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Creating group: {} for tenantId: {}", request.getGroupName(), tenantId);
        GroupDTO created = groupService.createGroup(request, tenantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * update an existing group
     * requires group.write role (for service principals) or iam.group.update permission (for users)
     *
     * @param groupId group id
     * @param request update request with optional fields
     * @param tenantId tenant id (optional - extracted from JWT if not provided)
     * @return updated group
     */
    @PutMapping("/{groupId}")
    @RequireRole({"group.write", "group.admin"})
    @RequirePermission("iam.group.update")
    public ResponseEntity<GroupDTO> updateGroup(
            @PathVariable UUID groupId,
            @Valid @RequestBody UpdateGroupRequest request,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Updating group: {} for tenantId: {}", groupId, tenantId);
        GroupDTO updated = groupService.updateGroup(groupId, request, tenantId);
        return ResponseEntity.ok(updated);
    }

    /**
     * delete a group (soft delete)
     * requires group.admin role (for service principals) or iam.group.delete permission (for users)
     *
     * @param groupId group id
     * @param tenantId tenant id (optional - extracted from JWT if not provided)
     * @return no content
     */
    @DeleteMapping("/{groupId}")
    @RequireRole({"group.admin"})
    @RequirePermission("iam.group.delete")
    public ResponseEntity<Void> deleteGroup(
            @PathVariable UUID groupId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Deleting group: {} for tenantId: {}", groupId, tenantId);
        groupService.deleteGroup(groupId, tenantId);
        return ResponseEntity.noContent().build();
    }

    /**
     * get all members of a group
     * requires group.read role (for service principals) or iam.group.member.list permission (for users)
     *
     * @param groupId group id
     * @param tenantId tenant id (optional - extracted from JWT if not provided)
     * @return list of group members
     */
    @GetMapping("/{groupId}/members")
    @RequireRole({"group.read", "group.write", "group.admin"})
    @RequirePermission("iam.group.member.list")
    public ResponseEntity<List<GroupMemberDTO>> getGroupMembers(
            @PathVariable UUID groupId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Getting members for group: {} tenantId: {}", groupId, tenantId);
        List<GroupMemberDTO> members = groupMemberService.getGroupMembers(groupId, tenantId);
        return ResponseEntity.ok(members);
    }

    /**
     * add a user to a group
     * requires group.write role (for service principals) or iam.group.member.add permission (for users)
     *
     * @param groupId group id
     * @param request add member request with userId
     * @param tenantId tenant id (optional - extracted from JWT if not provided)
     * @return created group member
     */
    @PostMapping("/{groupId}/members")
    @RequireRole({"group.write", "group.admin"})
    @RequirePermission("iam.group.member.add")
    public ResponseEntity<GroupMemberDTO> addGroupMember(
            @PathVariable UUID groupId,
            @Valid @RequestBody AddGroupMemberRequest request,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Adding member {} to group: {} tenantId: {}", request.getUserId(), groupId, tenantId);
        GroupMemberDTO member = groupMemberService.addMember(groupId, request, tenantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(member);
    }

    /**
     * remove a user from a group (soft delete)
     * requires group.write role (for service principals) or iam.group.member.remove permission (for users)
     *
     * @param groupId group id
     * @param userId user id to remove
     * @param tenantId tenant id (optional - extracted from JWT if not provided)
     * @return no content
     */
    @DeleteMapping("/{groupId}/members/{userId}")
    @RequireRole({"group.write", "group.admin"})
    @RequirePermission("iam.group.member.remove")
    public ResponseEntity<Void> removeGroupMember(
            @PathVariable UUID groupId,
            @PathVariable UUID userId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Removing member {} from group: {} tenantId: {}", userId, groupId, tenantId);
        groupMemberService.removeMember(groupId, userId, tenantId);
        return ResponseEntity.noContent().build();
    }

    // ============================================
    // Group Role Assignment Endpoints (Group-based RBAC)
    // ============================================

    /**
     * assign a role to a group at a specific resource scope
     * requires group.write role (for service principals) or iam.group.role.assign permission (for users)
     * for service principal tokens, tenantId must be provided as query parameter
     *
     * @param groupId group id
     * @param request assignment request with roleId and resourceId
     * @param tenantId tenant id (required for service principals, optional for users)
     * @return created group role assignment
     */
    @PostMapping("/{groupId}/roles")
    @RequireRole({"group.write", "group.admin"})
    @RequirePermission("iam.group.role.assign")
    public ResponseEntity<GroupRoleDTO> assignRoleToGroup(
            @PathVariable UUID groupId,
            @Valid @RequestBody AssignGroupRoleRequest request,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Assigning role {} to group {} at resource {}",
                request.getRoleId(), groupId, request.getResourceId());
        GroupRoleDTO groupRole = groupRoleService.assignRoleToGroup(groupId, request, tenantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(groupRole);
    }

    /**
     * get all role assignments for a group
     * requires group.read role (for service principals) or iam.group.role.list permission (for users)
     * tenantId can be optionally provided by service principals to specify target tenant context
     *
     * @param groupId group id
     * @param tenantId optional tenant id (required for service principals, derived from JWT for users)
     * @return list of group role assignments
     */
    @GetMapping("/{groupId}/roles")
    @RequireRole({"group.read", "group.write", "group.admin"})
    @RequirePermission("iam.group.role.list")
    public ResponseEntity<List<GroupRoleDTO>> getGroupRoles(
            @PathVariable UUID groupId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Getting role assignments for group {}", groupId);
        List<GroupRoleDTO> groupRoles = groupRoleService.getGroupRoles(groupId, tenantId);
        return ResponseEntity.ok(groupRoles);
    }

    /**
     * unassign a role from a group (soft delete)
     * requires group.write role (for service principals) or iam.group.role.unassign permission (for users)
     * tenantId can be optionally provided by service principals to specify target tenant context
     *
     * @param groupId group id
     * @param roleId role id
     * @param resourceId resource id
     * @param tenantId optional tenant id (required for service principals, derived from JWT for users)
     * @return no content
     */
    @DeleteMapping("/{groupId}/roles/{roleId}/resources/{resourceId}")
    @RequireRole({"group.write", "group.admin"})
    @RequirePermission("iam.group.role.unassign")
    public ResponseEntity<Void> unassignRoleFromGroup(
            @PathVariable UUID groupId,
            @PathVariable UUID roleId,
            @PathVariable UUID resourceId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Unassigning role {} from group {} at resource {}",
                roleId, groupId, resourceId);
        groupRoleService.unassignRoleFromGroup(groupId, roleId, resourceId, tenantId);
        return ResponseEntity.noContent().build();
    }
}

