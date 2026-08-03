package com.iam.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iam.dto.AssignGroupRoleRequest;
import com.iam.dto.GroupRoleDTO;
import com.iam.entity.Group;
import com.iam.entity.GroupRole;
import com.iam.entity.ResourceHierarchy;
import com.iam.entity.Role;
import com.iam.exception.ResourceAlreadyExistsException;
import com.iam.exception.ResourceNotFoundException;
import com.iam.repository.GroupRepository;
import com.iam.repository.GroupRoleRepository;
import com.iam.repository.ResourceHierarchyRepository;
import com.iam.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * qcell
 * service for managing group role assignments with hierarchical scope support
 * handles assign, list, and unassign operations for group-based RBAC
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GroupRoleService {

    private final GroupRoleRepository groupRoleRepository;
    private final GroupRepository groupRepository;
    private final RoleRepository roleRepository;
    private final ResourceHierarchyRepository resourceHierarchyRepository;
    private final AuditService auditService;
    private final SecurityContextService securityContextService;
    private final ObjectMapper objectMapper;

    /**
     * assign a role to a group at a specific resource scope
     *
     * @param groupId group id
     * @param request assignment request with role id and resource id
     * @param providedTenantId tenant id (optional - extracted from JWT if not provided)
     * @return group role dto with assignment details
     */
    @Transactional
    public GroupRoleDTO assignRoleToGroup(UUID groupId, AssignGroupRoleRequest request, UUID providedTenantId) {
        // resolve tenant id
        UUID tenantId = resolveTenantId(providedTenantId);
        String actorEmail = resolveActorEmail();

        log.info("Assigning role {} to group {} at resource {} for tenant {} by {}",
                request.getRoleId(), groupId, request.getResourceId(), tenantId, actorEmail);

        // validate group exists and is active
        Group group = groupRepository.findByGroupIdAndTenantId(groupId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found"));

        if (!group.getIsActive() || group.getIsDeleted()) {
            throw new IllegalArgumentException("Cannot assign role to inactive or deleted group");
        }

        // validate role exists and is active
        Role role = roleRepository.findById(request.getRoleId())
                .orElseThrow(() -> new ResourceNotFoundException("Role not found"));

        // ensure role belongs to tenant or is a system role
        if (role.getTenantId() != null && !role.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Role does not belong to this tenant");
        }

        if (!role.getIsActive() || role.getIsDeleted()) {
            throw new IllegalArgumentException("Cannot assign inactive or deleted role");
        }

        // validate resource exists and matches tenant
        ResourceHierarchy resource = resourceHierarchyRepository.findByIdAndTenantId(request.getResourceId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));

        // validate that role can be assigned at this resource type (ApplicableScopes check)
        validateRoleApplicableScope(role, resource);

        // check for duplicate assignment (group + role + resource + tenant)
        if (groupRoleRepository.existsByGroupRoleAndResource(groupId, request.getRoleId(), request.getResourceId(), tenantId)) {
            throw new ResourceAlreadyExistsException("Role already assigned to group at this resource scope");
        }

        // Check if there's a soft-deleted group role to restore
        // NOTE: If UNIQUE constraint exists on (GroupId, RoleId, ResourceId), we MUST restore rather than create new
        Optional<GroupRole> existingGroupRole = groupRoleRepository.findByGroupRoleAndResourceIncludingDeleted(
                groupId, request.getRoleId(), request.getResourceId(), tenantId);

        GroupRole groupRole;
        LocalDateTime now = LocalDateTime.now();

        if (existingGroupRole.isPresent() && existingGroupRole.get().getIsDeleted()) {
            // Restore the soft-deleted group role assignment
            groupRole = existingGroupRole.get();
            groupRole.setIsActive(true);
            groupRole.setIsDeleted(false);
            groupRole.setDeletedAtUTC(null);
            groupRole.setDeletedBy(null);
            groupRole.setUpdatedAtUTC(now);
            groupRole.setUpdatedBy(actorEmail);
            log.info("Restoring soft-deleted group role assignment for group {} role {} at resource {}",
                    groupId, request.getRoleId(), request.getResourceId());
        } else {
            // Create new group role assignment
            groupRole = GroupRole.builder()
                    .tenantId(tenantId)
                    .groupId(groupId)
                    .roleId(request.getRoleId())
                    .resourceId(request.getResourceId())
                    .scopeType(resource.getResourceType()) // set scopeType from resource
                    .isActive(true)
                    .isDeleted(false)
                    .createdAtUTC(now)
                    .updatedAtUTC(now)
                    .createdBy(actorEmail)
                    .updatedBy(actorEmail)
                    .build();
            log.info("Creating new group role assignment for group {} role {} at resource {}",
                    groupId, request.getRoleId(), request.getResourceId());
        }

        groupRole = groupRoleRepository.save(groupRole);

        log.info("Assigned role {} to group {} at resource {} successfully",
                role.getRoleName(), group.getGroupName(), resource.getResourceName());

        // audit log for group role assignment
        auditService.logGroupRoleAssignment(
                tenantId,
                groupId,
                group.getGroupName(),
                role.getRoleId(),
                role.getRoleName(),
                resource.getResourceId(),
                resource.getResourceName(),
                actorEmail,
                "Role assigned to group at " + resource.getResourceType() + " scope"
        );

        return mapToDTO(groupRole, group.getGroupName(), role.getRoleName(), resource.getResourceName());
    }

    /**
     * resolve tenant id from provided value, JWT context, or group lookup
     * enforces tenant isolation by validating provided tenantId matches JWT claim
     * for service principals (no tenantId in JWT), can resolve from group if groupId provided
     */
    private UUID resolveTenantId(UUID providedTenantId) {
        UUID jwtTenantId = securityContextService.getCustomerId();

        if (providedTenantId == null) {
            // no tenantId provided, use JWT
            if (jwtTenantId == null) {
                log.debug("Service principal token detected - tenantId not available");
                throw new IllegalArgumentException("tenantId is required (not available in token)");
            }
            return jwtTenantId;
        }

        // tenantId provided - validate it matches JWT for user tokens
        if (jwtTenantId != null && !jwtTenantId.equals(providedTenantId)) {
            log.error("Tenant ID mismatch - JWT: {}, Provided: {}", jwtTenantId, providedTenantId);
            throw new SecurityException("tenantId parameter does not match authenticated user's tenant");
        }

        // service principal (jwtTenantId is null) or matching tenantId
        return providedTenantId;
    }

    /**
     * resolve tenant id from group
     * used when service principal calls endpoints without explicit tenantId
     */
    private UUID resolveTenantIdFromGroup(UUID groupId) {
        log.debug("Resolving tenantId from group {}", groupId);
        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("Group not found: " + groupId));

        if (group.getIsDeleted()) {
            throw new IllegalArgumentException("Group is deleted: " + groupId);
        }

        return group.getTenantId();
    }

    /**
     * resolve actor email from JWT context
     */
    private String resolveActorEmail() {
        String email = securityContextService.getUserEmail();
        return email != null ? email : "system";
    }

    /**
     * get all roles assigned to a group
     *
     * @param groupId group id
     * @param providedTenantId tenant id (optional)
     * @return list of group role assignments
     */
    @Transactional(readOnly = true)
    public List<GroupRoleDTO> getGroupRoles(UUID groupId, UUID providedTenantId) {
        UUID tenantId = resolveTenantId(providedTenantId);

        log.info("Getting roles for group: {} tenant: {}", groupId, tenantId);

        // validate group exists and get group name
        Group group = groupRepository.findByGroupIdAndTenantId(groupId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found"));

        String groupName = group.getGroupName();

        List<GroupRole> groupRoles = groupRoleRepository.findActiveByGroupId(groupId, tenantId);

        // use the group name from the loaded Group object, not the lazy association
        return groupRoles.stream()
                .map(gr -> mapToDTO(
                        gr,
                        groupName,  // group name from earlier lookup
                        gr.getRole() != null ? gr.getRole().getRoleName() : null,
                        gr.getResource() != null ? gr.getResource().getResourceName() : null
                ))
                .collect(Collectors.toList());
    }

    /**
     * unassign a role from a group (soft delete)
     *
     * @param groupId group id
     * @param roleId role id
     * @param resourceId resource id
     * @param providedTenantId tenant id (optional)
     */
    @Transactional
    public void unassignRoleFromGroup(UUID groupId, UUID roleId, UUID resourceId, UUID providedTenantId) {
        UUID tenantId = resolveTenantId(providedTenantId);
        String actorEmail = resolveActorEmail();

        log.info("Unassigning role {} from group {} at resource {} for tenant {}",
                roleId, groupId, resourceId, tenantId);

        // find the assignment
        GroupRole groupRole = groupRoleRepository.findByGroupRoleAndResource(groupId, roleId, resourceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Group role assignment not found"));

        if (groupRole.getIsDeleted()) {
            throw new IllegalArgumentException("Group role assignment already deleted");
        }

        // soft delete
        LocalDateTime now = LocalDateTime.now();
        groupRole.setIsDeleted(true);
        groupRole.setIsActive(false);
        groupRole.setDeletedAtUTC(now);
        groupRole.setDeletedBy(actorEmail);
        groupRole.setUpdatedAtUTC(now);
        groupRole.setUpdatedBy(actorEmail);

        groupRoleRepository.save(groupRole);

        log.info("Unassigned role from group successfully");

        // audit log for group role removal
        auditService.logGroupRoleRemoval(
                tenantId,
                groupId,
                groupRole.getGroup() != null ? groupRole.getGroup().getGroupName() : "Unknown",
                roleId,
                groupRole.getRole() != null ? groupRole.getRole().getRoleName() : "Unknown",
                resourceId,
                groupRole.getResource() != null ? groupRole.getResource().getResourceName() : "Unknown",
                actorEmail,
                "Role unassigned from group"
        );
    }

    /**
     * get all groups with a specific role at a specific scope
     * used for admin queries
     *
     * @param roleId role id
     * @param resourceId resource id
     * @param providedTenantId tenant id (optional)
     * @return list of group role assignments
     */
    @Transactional(readOnly = true)
    public List<GroupRoleDTO> getGroupsWithRole(UUID roleId, UUID resourceId, UUID providedTenantId) {
        UUID tenantId = resolveTenantId(providedTenantId);

        log.info("Getting groups with role: {} at resource: {} for tenant: {}", roleId, resourceId, tenantId);

        List<GroupRole> groupRoles = groupRoleRepository.findByRoleIdAndResource(roleId, resourceId, tenantId);

        return groupRoles.stream()
                .map(gr -> mapToDTO(
                        gr,
                        gr.getGroup() != null ? gr.getGroup().getGroupName() : null,
                        gr.getRole() != null ? gr.getRole().getRoleName() : null,
                        gr.getResource() != null ? gr.getResource().getResourceName() : null
                ))
                .collect(Collectors.toList());
    }

    /**
     * validate that a role can be assigned at the given resource type
     * checks the role's ApplicableScopes JSON array against the resource type
     * uses Jackson to parse JSON safely instead of fragile string matching
     */
    private void validateRoleApplicableScope(Role role, ResourceHierarchy resource) {
        String applicableScopesJson = role.getApplicableScopes();
        String resourceType = resource.getResourceType();

        if (applicableScopesJson == null || applicableScopesJson.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Role '" + role.getRoleName() + "' has no ApplicableScopes defined. Cannot assign role."
            );
        }

        List<String> applicableScopes;
        try {
            // parse JSON array using Jackson for robust parsing
            // applicableScopes format: ["ORGANIZATION","COUNTRY","REGION","SITE","DEVICE"]
            applicableScopes = objectMapper.readValue(
                    applicableScopesJson,
                    new TypeReference<List<String>>() {}
            );
        } catch (Exception e) {
            log.error("Failed to parse ApplicableScopes JSON for role {}: {}", role.getRoleName(), applicableScopesJson, e);
            throw new IllegalArgumentException(
                    "Invalid ApplicableScopes JSON format for role '" + role.getRoleName() + "'"
            );
        }

        if (!applicableScopes.contains(resourceType)) {
            throw new IllegalArgumentException(
                    "Role '" + role.getRoleName() + "' cannot be assigned at resource type '" + resourceType + "'. " +
                            "This role can only be assigned at: " + applicableScopes
            );
        }

        log.debug("Validated: Role '{}' can be assigned at resource type '{}'", role.getRoleName(), resourceType);
    }

    /**
     * map group role entity to dto
     */
    private GroupRoleDTO mapToDTO(GroupRole groupRole, String groupName, String roleName, String resourceName) {
        return GroupRoleDTO.builder()
                .groupRoleId(groupRole.getGroupRoleId())
                .tenantId(groupRole.getTenantId())
                .groupId(groupRole.getGroupId())
                .groupName(groupName)
                .roleId(groupRole.getRoleId())
                .roleName(roleName)
                .resourceId(groupRole.getResourceId())
                .resourceName(resourceName)
                .scopeType(groupRole.getScopeType())
                .isActive(groupRole.getIsActive())
                .createdAtUTC(groupRole.getCreatedAtUTC())
                .createdBy(groupRole.getCreatedBy())
                .updatedAtUTC(groupRole.getUpdatedAtUTC())
                .updatedBy(groupRole.getUpdatedBy())
                .build();
    }
}
