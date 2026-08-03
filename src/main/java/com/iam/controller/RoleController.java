package com.iam.controller;

import com.iam.dto.CreateRoleRequest;
import com.iam.dto.RoleDTO;
import com.iam.service.RoleService;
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
 * rest controller for role management operations
 * provides endpoints for rbac role creation and management
 */
@RestController
@RequestMapping("/roles")
@RequiredArgsConstructor
@Slf4j
public class RoleController {

    private final RoleService roleService;
    private final SecurityContextService securityContextService;

    /**
     * resolve tenant id from provided parameter or jwt token
     * SECURITY: Validates caller-supplied tenantId against JWT claim for user tokens
     * NOTE: For role lookup endpoints, tenantId can be null (to fetch system roles)
     */
    private UUID resolveTenantId(UUID providedTenantId, boolean allowNull) {
        UUID jwtTenantId = securityContextService.getCustomerId();

        if (providedTenantId == null) {
            // If allowNull is true, we allow null (for system role lookup)
            if (allowNull) {
                return jwtTenantId; // Can be null for SP tokens
            }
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

    private UUID resolveTenantId(UUID providedTenantId) {
        return resolveTenantId(providedTenantId, false);
    }

    /**
     * get all roles for a tenant
     * note: no permission check - this endpoint is used by CLI to fetch available roles
     * returns system roles (tenantId=null) when no tenantId is provided
     *
     * @param tenantId tenant id (optional - if null, returns system roles)
     * @return list of roles
     */
    @GetMapping
    public ResponseEntity<List<RoleDTO>> getAllRoles(
            @RequestParam(required = false) UUID tenantId) {
        log.info("Getting all roles for tenantId: {}", tenantId);
        UUID effectiveTenantId = resolveTenantId(tenantId, true); // Allow null for system roles
        List<RoleDTO> roles = roleService.getAllRoles(effectiveTenantId);
        return ResponseEntity.ok(roles);
    }

    /**
     * get all roles applicable to a specific scope type
     * returns both system roles and tenant-specific roles that can be assigned at the given scope
     * note: no permission check - this endpoint is used by CLI and UI to fetch applicable roles
     *
     * @param scopeType the scope type (ORGANIZATION, COUNTRY, REGION, SITE, DEVICE)
     * @param tenantId tenant id (optional - if provided, includes tenant-specific roles)
     * @return list of roles applicable to the scope
     */
    @GetMapping("/scope/{scopeType}")
    public ResponseEntity<List<RoleDTO>> getRolesByScope(
            @PathVariable String scopeType,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Getting roles for scope: {} and tenantId: {}", scopeType, tenantId);
        UUID effectiveTenantId = resolveTenantId(tenantId, true); // Allow null for system roles
        List<RoleDTO> roles = roleService.getRolesByScope(scopeType, effectiveTenantId);
        return ResponseEntity.ok(roles);
    }

    /**
     * create a new role with permissions
     * requires iam.role.create permission
     * for service principal tokens, tenantId must be provided as query parameter
     *
     * @param request role creation request with name, description, permissions, and applicable scopes
     * @param tenantId tenant id (optional - if null, creates system role)
     * @return created role with generated id and timestamps
     */
    @PostMapping
    @RequirePermission("iam.role.create")
    public ResponseEntity<RoleDTO> createRole(
            @Valid @RequestBody CreateRoleRequest request,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Creating role: {}", request.getRoleName());
        UUID effectiveTenantId = resolveTenantId(tenantId, true); // Allow null for system roles
        RoleDTO created = roleService.createRole(request, effectiveTenantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}

