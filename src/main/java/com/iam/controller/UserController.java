package com.iam.controller;

import com.iam.service.SecurityContextService;
import com.iam.service.UserManagementService;
import com.qcell.iam.common.dto.UserRequest;
import com.qcell.iam.common.dto.UserResponse;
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
 * rest controller for user management operations
 * all endpoints enforce customer isolation via jwt token
 */
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@Slf4j
public class UserController {

    private final UserManagementService userManagementService;
    private final SecurityContextService securityContextService;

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
     * create new user
     * requires user.write role (for service principals) or iam.user.create permission (for users)
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @PostMapping
    @RequireRole({"user.write", "user.admin"})
    @RequirePermission("iam.user.create")
    public ResponseEntity<UserResponse> createUser(
            @Valid @RequestBody UserRequest request,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Creating user: {}", request.getEmail());

        UUID effectiveTenantId = resolveTenantId(tenantId);
        String createdBy = securityContextService.getUserEmail();

        UserResponse response = userManagementService.createUser(request, effectiveTenantId, createdBy);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * get user by id
     * requires user.read role (for service principals) or iam.user.read permission (for users)
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @GetMapping("/{userId}")
    @RequireRole({"user.read", "user.write", "user.admin"})
    @RequirePermission("iam.user.read")
    public ResponseEntity<UserResponse> getUserById(
            @PathVariable UUID userId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Getting user by id: {}", userId);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        UserResponse response = userManagementService.getUserById(userId, effectiveTenantId);

        return ResponseEntity.ok(response);
    }

    /**
     * get user by email
     * requires user.read role (for service principals) or iam.user.read permission (for users)
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @GetMapping("/email/{email}")
    @RequireRole({"user.read", "user.write", "user.admin"})
    @RequirePermission("iam.user.read")
    public ResponseEntity<UserResponse> getUserByEmail(
            @PathVariable String email,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Getting user by email: {}", email);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        UserResponse response = userManagementService.getUserByEmail(email, effectiveTenantId);

        return ResponseEntity.ok(response);
    }

    /**
     * get all users for the tenant
     * requires user.read role (for service principals) or iam.user.list permission (for users)
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @GetMapping
    @RequireRole({"user.read", "user.write", "user.admin"})
    @RequirePermission("iam.user.list")
    public ResponseEntity<List<UserResponse>> getAllUsers(
            @RequestParam(required = false, defaultValue = "false") boolean activeOnly,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Getting all users, activeOnly: {}", activeOnly);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        List<UserResponse> response = activeOnly
                ? userManagementService.getActiveUsers(effectiveTenantId)
                : userManagementService.getAllUsers(effectiveTenantId);

        return ResponseEntity.ok(response);
    }

    /**
     * update user
     * requires user.write role (for service principals) or iam.user.update permission (for users)
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @PutMapping("/{userId}")
    @RequireRole({"user.write", "user.admin"})
    @RequirePermission("iam.user.update")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable UUID userId,
            @Valid @RequestBody UserRequest request,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Updating user: {}", userId);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        String updatedBy = securityContextService.getUserEmail();

        UserResponse response = userManagementService.updateUser(userId, request, effectiveTenantId, updatedBy);

        return ResponseEntity.ok(response);
    }

    /**
     * delete user (soft delete)
     * requires user.admin role (for service principals) or iam.user.delete permission (for users)
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @DeleteMapping("/{userId}")
    @RequireRole({"user.admin"})
    @RequirePermission("iam.user.delete")
    public ResponseEntity<Void> deleteUser(
            @PathVariable UUID userId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Deleting user: {}", userId);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        String deletedBy = securityContextService.getUserEmail();

        userManagementService.deleteUser(userId, effectiveTenantId, deletedBy);

        return ResponseEntity.noContent().build();
    }

    /**
     * retry failed sync for a user
     * requires user.admin role (for service principals) or iam.user.update permission (for users)
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @PostMapping("/{userId}/retry-sync")
    @RequireRole({"user.admin"})
    @RequirePermission("iam.user.update")
    public ResponseEntity<UserResponse> retrySync(
            @PathVariable UUID userId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Retrying sync for user: {}", userId);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        String retryBy = securityContextService.getUserEmail();

        UserResponse response = userManagementService.retrySync(userId, effectiveTenantId, retryBy);

        return ResponseEntity.ok(response);
    }
}

