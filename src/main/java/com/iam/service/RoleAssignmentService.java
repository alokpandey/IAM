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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * qcell
 * service for managing scope-based role assignments
 * implements hierarchical role assignment for rbac
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RoleAssignmentService {

    private final RoleAssignmentRepository roleAssignmentRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final ResourceHierarchyRepository resourceHierarchyRepository;
    private final SecurityContextService securityContextService;
    private final AuditService auditService;

    /**
     * resolve tenant id from provided parameter or jwt token
     * SECURITY: Validates caller-supplied tenantId against JWT claim for user tokens
     *
     * @param providedTenantId optional tenant id
     * @return resolved tenant id
     * @throws IllegalArgumentException if tenant id cannot be determined or validation fails
     */
    private UUID resolveTenantId(UUID providedTenantId) {
        // get tenantId from JWT (null for service principals, present for user tokens)
        UUID jwtTenantId = securityContextService.getCustomerId();

        // if no tenantId provided, use JWT tenantId
        if (providedTenantId == null) {
            if (jwtTenantId == null) {
                throw new IllegalArgumentException("tenantId is required (not available in token)");
            }
            return jwtTenantId;
        }

        // if user token has tenantId, validate that provided matches JWT
        if (jwtTenantId != null && !jwtTenantId.equals(providedTenantId)) {
            log.error("Tenant ID mismatch - JWT: {}, Provided: {}", jwtTenantId, providedTenantId);
            throw new SecurityException("tenantId parameter does not match authenticated user's tenant");
        }

        // for service principals (jwtTenantId is null), trust the provided tenantId
        return providedTenantId;
    }

    /**
     * assign a role to a user at a specific resource scope
     */
    @Transactional
    public RoleAssignmentDTO assignRole(AssignRoleRequest request, UUID providedTenantId) {
        UUID tenantId = resolveTenantId(providedTenantId);
        String userEmail = securityContextService.getUserEmail();
        if (userEmail == null) {
            userEmail = "system";
        }

        log.info("Assigning role {} to user {} at resource {} for tenant {}", 
                request.getRoleId(), request.getUserId(), request.getResourceId(), tenantId);

        // validate user exists
        User user = userRepository.findByIdAndCustomerId(request.getUserId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // validate role exists (check both tenant-specific and system roles)
        Role role = roleRepository.findById(request.getRoleId())
                .orElseThrow(() -> new ResourceNotFoundException("Role not found"));

        // ensure role belongs to tenant or is a system role
        if (role.getTenantId() != null && !role.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Role does not belong to this tenant");
        }

        // validate resource exists
        ResourceHierarchy resource = resourceHierarchyRepository.findByIdAndTenantId(request.getResourceId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));

        // validate that role can be assigned at this resource type (ApplicableScopes check)
        validateRoleApplicableScope(role, resource);

        // check if assignment already exists
        if (roleAssignmentRepository.existsByUserRoleAndResource(
                request.getUserId(), request.getRoleId(), request.getResourceId(), tenantId)) {
            throw new IllegalArgumentException("Role already assigned to user at this resource");
        }

        // create role assignment
        LocalDateTime now = LocalDateTime.now();
        RoleAssignment assignment = RoleAssignment.builder()
                .tenantId(tenantId)
                .userId(request.getUserId())
                .roleId(request.getRoleId())
                .resourceId(request.getResourceId())
                .scopeType(resource.getResourceType())
                .assignmentReason(null)
                .isActive(true)
                .isDeleted(false)
                .createdAtUTC(now)
                .updatedAtUTC(now)
                .createdBy(userEmail)
                .updatedBy(userEmail)
                .build();

        assignment = roleAssignmentRepository.save(assignment);

        log.info("Assigned role {} to user {} at resource {}", role.getRoleName(), user.getUserId(), resource.getResourceName());

        // audit log for role assignment
        auditService.logRoleAssignment(
                tenantId,
                user.getUserId(),
                role.getRoleId(),
                role.getRoleName(),
                resource.getResourceId(),
                resource.getResourceName(),
                userEmail
        );

        return mapToDTO(assignment, role.getRoleName(), resource.getResourceName());
    }

    /**
     * get all role assignments for a user
     */
    @Transactional(readOnly = true)
    public List<RoleAssignmentDTO> getUserAssignments(UUID userId, UUID tenantId) {
        log.info("Getting role assignments for user {} in tenant {}", userId, tenantId);

        List<RoleAssignment> assignments = roleAssignmentRepository.findByUserIdWithRoleAndResource(userId, tenantId);

        return assignments.stream()
                .map(a -> mapToDTO(a, a.getRole().getRoleName(), a.getResource().getResourceName()))
                .collect(Collectors.toList());
    }

    /**
     * get all role assignments for a resource
     */
    @Transactional(readOnly = true)
    public List<RoleAssignmentDTO> getResourceAssignments(UUID resourceId, UUID tenantId) {
        log.info("Getting role assignments for resource {} in tenant {}", resourceId, tenantId);

        List<RoleAssignment> assignments = roleAssignmentRepository.findByResourceIdAndTenantId(resourceId, tenantId);

        return assignments.stream()
                .map(a -> {
                    String roleName = a.getRole() != null ? a.getRole().getRoleName() : null;
                    String resourceName = a.getResource() != null ? a.getResource().getResourceName() : null;
                    return mapToDTO(a, roleName, resourceName);
                })
                .collect(Collectors.toList());
    }

    /**
     * get assignment by id
     */
    @Transactional(readOnly = true)
    public RoleAssignmentDTO getAssignmentById(UUID assignmentId, UUID tenantId) {
        log.info("Getting assignment {} for tenant {}", assignmentId, tenantId);

        RoleAssignment assignment = roleAssignmentRepository.findByIdAndTenantId(assignmentId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found"));

        String roleName = assignment.getRole() != null ? assignment.getRole().getRoleName() : null;
        String resourceName = assignment.getResource() != null ? assignment.getResource().getResourceName() : null;

        return mapToDTO(assignment, roleName, resourceName);
    }

    /**
     * update assignment details
     */
    @Transactional
    public RoleAssignmentDTO updateAssignment(UUID assignmentId, UpdateRoleAssignmentRequest request, UUID tenantId) {
        log.info("Updating assignment {} for tenant {}", assignmentId, tenantId);

        RoleAssignment assignment = roleAssignmentRepository.findByIdAndTenantId(assignmentId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found"));

        String userEmail = securityContextService.getUserEmail();
        if (userEmail == null) {
            userEmail = "system";
        }

        // update only provided fields
        boolean updated = false;

        if (request.getIsActive() != null) {
            assignment.setIsActive(request.getIsActive());
            updated = true;
        }

        if (updated) {
            assignment.setUpdatedAtUTC(LocalDateTime.now());
            assignment.setUpdatedBy(userEmail);
            assignment = roleAssignmentRepository.save(assignment);
            log.info("Updated assignment {}", assignmentId);
        } else {
            log.info("No changes to update for assignment {}", assignmentId);
        }

        String roleName = assignment.getRole() != null ? assignment.getRole().getRoleName() : null;
        String resourceName = assignment.getResource() != null ? assignment.getResource().getResourceName() : null;

        return mapToDTO(assignment, roleName, resourceName);
    }

    /**
     * revoke a role assignment
     */
    @Transactional
    public void revokeAssignment(UUID assignmentId, UUID tenantId) {
        log.info("Revoking assignment {} for tenant {}", assignmentId, tenantId);

        RoleAssignment assignment = roleAssignmentRepository.findByIdAndTenantId(assignmentId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found"));

        String userEmail = securityContextService.getUserEmail();
        if (userEmail == null) {
            userEmail = "system";
        }

        assignment.setIsDeleted(true);
        assignment.setDeletedAtUTC(LocalDateTime.now());
        assignment.setDeletedBy(userEmail);

        roleAssignmentRepository.save(assignment);

        log.info("Revoked assignment {}", assignmentId);

        // audit log for role unassignment
        String roleName = assignment.getRole() != null ? assignment.getRole().getRoleName() : "unknown";
        String resourceName = assignment.getResource() != null ? assignment.getResource().getResourceName() : "unknown";

        auditService.logRoleUnassignment(
                tenantId,
                assignmentId,
                assignment.getUserId(),
                assignment.getRoleId(),
                roleName,
                assignment.getResourceId(),
                resourceName,
                userEmail
        );
    }

    /**
     * map entity to dto
     */
    private RoleAssignmentDTO mapToDTO(RoleAssignment assignment, String roleName, String resourceName) {
        return RoleAssignmentDTO.builder()
                .scopeAssignmentId(assignment.getScopeAssignmentId())
                .tenantId(assignment.getTenantId())
                .userId(assignment.getUserId())
                .roleId(assignment.getRoleId())
                .roleName(roleName)
                .resourceId(assignment.getResourceId())
                .resourceName(resourceName)
                .scopeType(assignment.getScopeType())
                .isActive(assignment.getIsActive())
                .createdAtUTC(assignment.getCreatedAtUTC())
                .createdBy(assignment.getCreatedBy())
                .build();
    }

    /**
     * validate that a role can be assigned at the given resource type
     * checks the role's ApplicableScopes JSON array against the resource type
     */
    private void validateRoleApplicableScope(Role role, ResourceHierarchy resource) {
        String applicableScopes = role.getApplicableScopes();
        String resourceType = resource.getResourceType();

        if (applicableScopes == null || applicableScopes.trim().isEmpty()) {
            throw new IllegalArgumentException(
                "Role '" + role.getRoleName() + "' has no ApplicableScopes defined. Cannot assign role."
            );
        }

        // parse JSON array to check if resource type is in applicable scopes
        // applicableScopes format: ["ORGANIZATION","COUNTRY","REGION","SITE","DEVICE"]
        if (!applicableScopes.contains("\"" + resourceType + "\"")) {
            throw new IllegalArgumentException(
                "Role '" + role.getRoleName() + "' cannot be assigned at resource type '" + resourceType + "'. " +
                "This role can only be assigned at: " + applicableScopes
            );
        }

        log.debug("Validated: Role '{}' can be assigned at resource type '{}'", role.getRoleName(), resourceType);
    }
}

