package com.iam.controller;

import com.iam.dto.AssignRoleRequest;
import com.iam.dto.RoleAssignmentDTO;
import com.iam.dto.UpdateRoleAssignmentRequest;
import com.iam.exception.InvalidRequestException;
import com.iam.service.RoleAssignmentService;
import com.iam.service.SecurityContextService;
import com.qcell.iam.security.annotation.RequirePermission;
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
 * rest controller for role assignments
 * provides endpoints for assigning and managing roles at specific resource scopes
 * requires specific iam permissions for operations
 */
@RestController
@RequestMapping("/role-assignments")
@RequiredArgsConstructor
@Slf4j
public class RoleAssignmentController {

    private final RoleAssignmentService roleAssignmentService;
    private final SecurityContextService securityContextService;

    /**
     * resolve tenant id from provided parameter or jwt token
     * SECURITY: Validates caller-supplied tenantId against JWT claim for user tokens
     */
    private UUID resolveTenantId(UUID providedTenantId) {
        UUID jwtTenantId = securityContextService.getCustomerId();

        if (providedTenantId == null) {
            if (jwtTenantId == null) {
                throw new IllegalArgumentException("tenantId is required (not available in token)");
            }
            return jwtTenantId;
        }

        if (jwtTenantId != null && !jwtTenantId.equals(providedTenantId)) {
            log.error("Tenant ID mismatch - JWT: {}, Provided: {}", jwtTenantId, providedTenantId);
            throw new SecurityException("tenantId parameter does not match authenticated user's tenant");
        }

        return providedTenantId;
    }

    /**
     * assign a role to a user at a specific resource scope
     * requires iam.role-assignment.create permission
     * tenantId is required as role assignments are always tenant-scoped
     */
    @PostMapping
    @RequirePermission("iam.role-assignment.create")
    public ResponseEntity<RoleAssignmentDTO> assignRole(
            @Valid @RequestBody AssignRoleRequest request,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Assigning role {} to user {} at resource {}",
                request.getRoleId(), request.getUserId(), request.getResourceId());

        UUID effectiveTenantId = resolveTenantId(tenantId);
        RoleAssignmentDTO assignment = roleAssignmentService.assignRole(request, effectiveTenantId);

        return ResponseEntity.status(HttpStatus.CREATED).body(assignment);
    }

    /**
     * get all role assignments for a user
     * requires iam.role-assignment.read permission
     * users can view their own assignments without permission (allowSelf=true)
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @GetMapping("/user/{userId}")
    @RequirePermission(value = "iam.role-assignment.read", allowSelf = true)
    public ResponseEntity<List<RoleAssignmentDTO>> getUserAssignments(
            @PathVariable UUID userId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Getting role assignments for user: {}", userId);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        List<RoleAssignmentDTO> assignments = roleAssignmentService.getUserAssignments(userId, effectiveTenantId);

        return ResponseEntity.ok(assignments);
    }

    /**
     * get all role assignments for a resource
     * requires iam.role-assignment.read permission
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @GetMapping("/resource/{resourceId}")
    @RequirePermission("iam.role-assignment.read")
    public ResponseEntity<List<RoleAssignmentDTO>> getResourceAssignments(
            @PathVariable UUID resourceId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Getting role assignments for resource: {}", resourceId);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        List<RoleAssignmentDTO> assignments = roleAssignmentService.getResourceAssignments(resourceId, effectiveTenantId);

        return ResponseEntity.ok(assignments);
    }

    /**
     * get assignment by id
     * requires iam.role-assignment.read permission
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @GetMapping("/{assignmentId}")
    @RequirePermission("iam.role-assignment.read")
    public ResponseEntity<RoleAssignmentDTO> getAssignment(
            @PathVariable UUID assignmentId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Getting assignment: {}", assignmentId);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        RoleAssignmentDTO assignment = roleAssignmentService.getAssignmentById(assignmentId, effectiveTenantId);

        return ResponseEntity.ok(assignment);
    }

    /**
     * update assignment details
     * requires iam.role-assignment.update permission
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @PutMapping("/{assignmentId}")
    @RequirePermission("iam.role-assignment.update")
    public ResponseEntity<RoleAssignmentDTO> updateAssignment(
            @PathVariable UUID assignmentId,
            @Valid @RequestBody UpdateRoleAssignmentRequest request,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Updating assignment: {}", assignmentId);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        RoleAssignmentDTO assignment = roleAssignmentService.updateAssignment(assignmentId, request, effectiveTenantId);

        return ResponseEntity.ok(assignment);
    }

    /**
     * revoke a role assignment
     * requires iam.role-assignment.delete permission
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @DeleteMapping("/{assignmentId}")
    @RequirePermission("iam.role-assignment.delete")
    public ResponseEntity<Void> revokeAssignment(
            @PathVariable UUID assignmentId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Revoking assignment: {}", assignmentId);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        roleAssignmentService.revokeAssignment(assignmentId, effectiveTenantId);

        return ResponseEntity.noContent().build();
    }
}

