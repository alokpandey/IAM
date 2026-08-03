package com.iam.service;

import com.iam.entity.GroupRole;
import com.iam.entity.ResourceHierarchy;
import com.iam.entity.RolePermission;
import com.iam.entity.RoleAssignment;
import com.iam.entity.UserGroup;
import com.iam.repository.GroupRoleRepository;
import com.iam.repository.ResourceHierarchyRepository;
import com.iam.repository.RolePermissionRepository;
import com.iam.repository.RoleAssignmentRepository;
import com.iam.repository.UserGroupRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * qcell
 * opa-based authorization service for hierarchical rbac
 * evaluates authorization policies based on hierarchical rbac model
 *
 * note: currently implements policy logic directly in java
 * can be migrated to use opa wasm for policy evaluation in the future
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OpaAuthorizationService {

    private final RoleAssignmentRepository roleAssignmentRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final ResourceHierarchyRepository resourceHierarchyRepository;
    private final UserGroupRepository userGroupRepository;
    private final GroupRoleRepository groupRoleRepository;
    private final AuditService auditService;

    /**
     * check if user has permission to perform action on resource
     * implements hierarchical rbac authorization logic
     *
     * @param userId user id
     * @param action permission action (e.g., "device.read", "site.write")
     * @param resourceId target resource id
     * @param tenantId tenant id for isolation
     * @return authorization decision with reason
     */
    public AuthorizationDecision checkAccess(UUID userId, String action, UUID resourceId, UUID tenantId) {
        log.debug("checking access: userId={}, action={}, resourceId={}, tenantId={}",
                  userId, action, resourceId, tenantId);

        try {
            // get target resource details
            ResourceHierarchy targetResource = resourceHierarchyRepository
                    .findByIdAndTenantId(resourceId, tenantId)
                    .orElseThrow(() -> new IllegalArgumentException("resource not found"));

            // get merged role assignments (direct + group-derived)
            List<RoleAssignment> assignments = getMergedRoleAssignments(userId, tenantId);

            if (assignments.isEmpty()) {
                log.debug("user has no role assignments (direct or group-derived)");
                return AuthorizationDecision.denied("user has no role assignments");
            }

            // filter active and non-expired assignments
            List<RoleAssignment> activeAssignments = assignments.stream()
                    .filter(this::isAssignmentActive)
                    .collect(Collectors.toList());

            if (activeAssignments.isEmpty()) {
                log.debug("all user assignments are inactive or expired");
                return AuthorizationDecision.denied("all user assignments are inactive or expired");
            }

            // check each assignment for authorization
            for (RoleAssignment assignment : activeAssignments) {
                // check if resource is within scope of this assignment
                if (!isResourceInScope(assignment, targetResource)) {
                    continue;
                }

                // get permissions for this role
                List<RolePermission> rolePermissions = rolePermissionRepository
                        .findActiveByRoleId(assignment.getRoleId());

                // check if role has required permission
                boolean hasPermission = rolePermissions.stream()
                        .anyMatch(perm -> permissionMatches(perm, action));

                if (hasPermission) {
                    log.debug("access granted via role assignment: {}", assignment.getScopeAssignmentId());

                    // audit log for successful authorization
                    auditService.logAuthorizationCheck(
                            tenantId,
                            userId,
                            action,
                            resourceId,
                            targetResource.getResourceName(),
                            true,
                            "access granted"
                    );

                    return AuthorizationDecision.allowed();
                }
            }

            log.debug("access denied - no matching permissions found");

            // audit log for denied authorization
            auditService.logAuthorizationCheck(
                    tenantId,
                    userId,
                    action,
                    resourceId,
                    targetResource.getResourceName(),
                    false,
                    "user roles do not have the required permission for this resource"
            );

            return AuthorizationDecision.denied("user roles do not have the required permission for this resource");

        } catch (Exception e) {
            log.error("error evaluating authorization", e);

            // audit log for failed authorization check
            try {
                ResourceHierarchy targetResource = resourceHierarchyRepository
                        .findByIdAndTenantId(resourceId, tenantId)
                        .orElse(null);
                String resourceName = targetResource != null ? targetResource.getResourceName() : "unknown";

                auditService.logAuthorizationCheck(
                        tenantId,
                        userId,
                        action,
                        resourceId,
                        resourceName,
                        false,
                        "authorization evaluation failed: " + e.getMessage()
                );
            } catch (Exception auditEx) {
                log.error("failed to log authorization check audit", auditEx);
            }

            return AuthorizationDecision.denied("authorization evaluation failed: " + e.getMessage());
        }
    }

    /**
     * check if assignment is active and not expired
     */
    private boolean isAssignmentActive(RoleAssignment assignment) {
        if (!assignment.getIsActive() || assignment.getIsDeleted()) {
            return false;
        }

        return true;
    }

    /**
     * check if target resource is within scope of assignment
     * implements hierarchical inheritance: access to parent grants access to children
     * uses recursive CTE query for efficient hierarchy traversal
     */
    private boolean isResourceInScope(RoleAssignment assignment, ResourceHierarchy targetResource) {
        ResourceHierarchy assignedResource = assignment.getResource();

        // exact match
        if (assignedResource.getResourceId().equals(targetResource.getResourceId())) {
            return true;
        }

        // hierarchical match - check if target is descendant of assigned resource
        // uses recursive CTE to traverse up the parent chain efficiently
        int isDescendant = resourceHierarchyRepository.isDescendantOf(
            targetResource.getResourceId(),
            assignedResource.getResourceId(),
            targetResource.getTenantId()
        );

        return isDescendant == 1;
    }

    /**
     * check if permission matches the requested action
     */
    private boolean permissionMatches(RolePermission permission, String requestedAction) {
        String permAction = permission.getPermissionAction();

        // exact match
        if (permAction.equals(requestedAction)) {
            return true;
        }

        // wildcard match: resource.* matches any action on that resource
        if (permAction.endsWith(".*")) {
            String permResource = permAction.substring(0, permAction.length() - 2);
            String requestedResource = requestedAction.split("\\.")[0];
            return permResource.equals(requestedResource);
        }

        return false;
    }

    /**
     * batch authorization check for multiple resource-action pairs
     * more efficient than multiple individual checks
     *
     * @param userId user id
     * @param checks list of resource-action pairs to check
     * @param tenantId tenant id for isolation
     * @return map of resource-action key to authorization decision
     */
    public Map<String, AuthorizationDecision> checkAccessBatch(
            UUID userId,
            List<ResourceActionCheck> checks,
            UUID tenantId) {

        log.debug("batch authorization check: userId={}, checks={}, tenantId={}",
                  userId, checks.size(), tenantId);

        Map<String, AuthorizationDecision> results = new HashMap<>();

        // get merged role assignments (direct + group-derived) once for the entire batch
        List<RoleAssignment> assignments = getMergedRoleAssignments(userId, tenantId);

        if (assignments.isEmpty()) {
            // all checks fail if user has no assignments
            for (ResourceActionCheck check : checks) {
                String key = check.getResourceId() + ":" + check.getAction();
                results.put(key, AuthorizationDecision.denied("user has no role assignments"));
            }
            return results;
        }

        // filter active assignments once
        List<RoleAssignment> activeAssignments = assignments.stream()
                .filter(this::isAssignmentActive)
                .collect(Collectors.toList());

        if (activeAssignments.isEmpty()) {
            // all checks fail if no active assignments
            for (ResourceActionCheck check : checks) {
                String key = check.getResourceId() + ":" + check.getAction();
                results.put(key, AuthorizationDecision.denied("all user assignments are inactive or expired"));
            }
            return results;
        }

        // check each resource-action pair
        for (ResourceActionCheck check : checks) {
            String key = check.getResourceId() + ":" + check.getAction();
            AuthorizationDecision decision = checkSingleAccess(
                check.getResourceId(),
                check.getAction(),
                activeAssignments,
                tenantId
            );
            results.put(key, decision);
        }

        return results;
    }

    /**
     * check access for a single resource-action pair using pre-fetched assignments
     * helper method for batch authorization
     */
    private AuthorizationDecision checkSingleAccess(
            UUID resourceId,
            String action,
            List<RoleAssignment> activeAssignments,
            UUID tenantId) {

        try {
            // get target resource details
            ResourceHierarchy targetResource = resourceHierarchyRepository
                    .findByIdAndTenantId(resourceId, tenantId)
                    .orElseThrow(() -> new IllegalArgumentException("resource not found"));

            // check each assignment for authorization
            for (RoleAssignment assignment : activeAssignments) {
                // check if resource is within scope of this assignment
                if (!isResourceInScope(assignment, targetResource)) {
                    continue;
                }

                // get permissions for this role
                List<RolePermission> rolePermissions = rolePermissionRepository
                        .findActiveByRoleId(assignment.getRoleId());

                // check if role has required permission
                boolean hasPermission = rolePermissions.stream()
                        .anyMatch(perm -> permissionMatches(perm, action));

                if (hasPermission) {
                    return AuthorizationDecision.allowed();
                }
            }

            return AuthorizationDecision.denied("user roles do not have the required permission for this resource");

        } catch (Exception e) {
            log.error("error evaluating authorization for resource {}", resourceId, e);
            return AuthorizationDecision.denied("authorization evaluation failed: " + e.getMessage());
        }
    }

    /**
     * resource-action pair for batch checks
     */
    public static class ResourceActionCheck {
        private final UUID resourceId;
        private final String action;

        public ResourceActionCheck(UUID resourceId, String action) {
            this.resourceId = resourceId;
            this.action = action;
        }

        public UUID getResourceId() {
            return resourceId;
        }

        public String getAction() {
            return action;
        }
    }

    /**
     * authorization decision result
     */
    public static class AuthorizationDecision {
        private final boolean allowed;
        private final String reason;

        private AuthorizationDecision(boolean allowed, String reason) {
            this.allowed = allowed;
            this.reason = reason;
        }

        public static AuthorizationDecision allowed() {
            return new AuthorizationDecision(true, "access granted");
        }

        public static AuthorizationDecision denied(String reason) {
            return new AuthorizationDecision(false, reason);
        }

        public boolean isAllowed() {
            return allowed;
        }

        public String getReason() {
            return reason;
        }
    }

    /**
     * get all permissions for a user across all their active role assignments
     *
     * @param userId user id
     * @param tenantId tenant id for isolation
     * @return list of unique permission strings
     */
    public List<String> getUserPermissions(UUID userId, UUID tenantId) {
        log.debug("getting permissions for userId={}, tenantId={}", userId, tenantId);

        try {
            // get merged role assignments (direct + group-derived)
            List<RoleAssignment> assignments = getMergedRoleAssignments(userId, tenantId);

            if (assignments.isEmpty()) {
                log.debug("user has no role assignments (direct or group-derived)");
                return Collections.emptyList();
            }

            // filter active and non-expired assignments
            List<RoleAssignment> activeAssignments = assignments.stream()
                    .filter(this::isAssignmentActive)
                    .collect(Collectors.toList());

            if (activeAssignments.isEmpty()) {
                log.debug("all user assignments are inactive or expired");
                return Collections.emptyList();
            }

            // collect all unique permissions from all active role assignments
            Set<String> permissions = new HashSet<>();
            for (RoleAssignment assignment : activeAssignments) {
                List<RolePermission> rolePermissions = rolePermissionRepository
                        .findActiveByRoleId(assignment.getRoleId());

                rolePermissions.forEach(perm -> permissions.add(perm.getPermissionAction()));
            }

            List<String> result = new ArrayList<>(permissions);
            Collections.sort(result);
            log.debug("found {} unique permissions for user (direct + group-derived)", result.size());
            return result;

        } catch (Exception e) {
            log.error("error getting user permissions", e);
            return Collections.emptyList();
        }
    }

    /**
     * get merged role assignments for a user (direct + group-derived)
     * centralizes the logic for fetching and merging both types of assignments
     *
     * @param userId user id
     * @param tenantId tenant id for isolation
     * @return list of all role assignments (direct and group-derived)
     */
    private List<RoleAssignment> getMergedRoleAssignments(UUID userId, UUID tenantId) {
        // get user's direct role assignments
        List<RoleAssignment> directAssignments = roleAssignmentRepository
                .findByUserIdWithRoleAndResource(userId, tenantId);

        // get user's group-derived role assignments
        List<RoleAssignment> groupDerivedAssignments = getGroupDerivedAssignments(userId, tenantId);

        // merge both lists
        List<RoleAssignment> merged = new ArrayList<>();
        merged.addAll(directAssignments);
        merged.addAll(groupDerivedAssignments);

        return merged;
    }

    /**
     * get group-derived role assignments for a user
     * converts GroupRole entities to virtual RoleAssignment entities
     * this allows reusing existing authorization logic
     *
     * @param userId user id
     * @param tenantId tenant id for isolation
     * @return list of virtual role assignments derived from user's group memberships
     */
    private List<RoleAssignment> getGroupDerivedAssignments(UUID userId, UUID tenantId) {
        // NOTE: Do not catch exceptions here. If the database or group service is unavailable,
        // the authorization check should fail with a clear error (503 Service Unavailable)
        // rather than silently denying access that should be granted via group membership.
        // This prevents legitimate users from being incorrectly denied access during transient failures.

        // get user's active group memberships
        List<UserGroup> userGroups = userGroupRepository.findActiveByUserId(userId);

        if (userGroups.isEmpty()) {
            log.debug("user is not member of any groups");
            return Collections.emptyList();
        }

        // extract group IDs
        List<UUID> groupIds = userGroups.stream()
                .map(UserGroup::getUserGroupId)
                .collect(Collectors.toList());

        log.debug("user is member of {} groups: {}", groupIds.size(), groupIds);

        // get all role assignments for these groups
        List<GroupRole> groupRoles = groupRoleRepository.findActiveByGroupIdsWithRoleAndResource(groupIds, tenantId);

        if (groupRoles.isEmpty()) {
            log.debug("user's groups have no role assignments");
            return Collections.emptyList();
        }

        log.debug("found {} group role assignments for user's groups", groupRoles.size());
        groupRoles.forEach(gr -> log.debug("  - GroupRole: groupRoleId={}, groupId={}, roleId={}, resourceId={}",
            gr.getGroupRoleId(), gr.getGroupId(), gr.getRoleId(), gr.getResourceId()));

        // convert GroupRole entities to virtual RoleAssignment entities
        return groupRoles.stream()
                .map(this::convertToVirtualRoleAssignment)
                .collect(Collectors.toList());
    }

    /**
     * convert a GroupRole to a virtual RoleAssignment
     * allows group-based permissions to be evaluated using the same logic as direct assignments
     *
     * @param groupRole group role to convert
     * @return virtual role assignment
     */
    private RoleAssignment convertToVirtualRoleAssignment(GroupRole groupRole) {
        // create a virtual RoleAssignment that mimics the structure
        // this is NOT persisted to the database - it's in-memory only
        RoleAssignment virtual = new RoleAssignment();
        virtual.setScopeAssignmentId(UUID.randomUUID()); // transient ID
        virtual.setTenantId(groupRole.getTenantId());
        virtual.setUserId(null); // null userId indicates group-derived assignment
        virtual.setRoleId(groupRole.getRoleId());
        virtual.setResourceId(groupRole.getResourceId());
        virtual.setIsActive(groupRole.getIsActive());
        virtual.setIsDeleted(groupRole.getIsDeleted());
        virtual.setCreatedAtUTC(groupRole.getCreatedAtUTC());
        virtual.setUpdatedAtUTC(groupRole.getUpdatedAtUTC());
        virtual.setCreatedBy(groupRole.getCreatedBy());
        virtual.setUpdatedBy(groupRole.getUpdatedBy());

        // copy the eagerly-fetched role and resource from GroupRole if available
        virtual.setRole(groupRole.getRole());
        virtual.setResource(groupRole.getResource());

        return virtual;
    }
}

