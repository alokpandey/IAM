package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * qcell
 * request dto for authorization check endpoint
 * validates user permission to perform action on resource
 *
 * SECURITY MODEL - three use cases:
 *
 * 1. Self-check (regular users):
 *    - omit userId and tenantId (both null)
 *    - system derives both from authenticated JWT token
 *    - no special permission/role required
 *    - user can only check their own access
 *
 * 2. Admin override (iam admins):
 *    - provide userId in request to check another user
 *    - omit tenantId (system enforces same-tenant restriction)
 *    - requires 'iam.auth.check-access' permission (assigned to iam-admin role)
 *    - admin can only check users in their own tenant
 *
 * 3. Service principal delegation:
 *    - provide both userId and tenantId in request
 *    - requires 'iam.authorization.delegate' azure entra app role
 *    - can check any user in any tenant (cross-tenant allowed)
 *
 * Security validations in controller:
 * - If userId provided && user context: requires 'iam.auth.check-access' permission
 * - If userId provided && SP context: requires 'iam.authorization.delegate' role
 * - If admin (not SP): tenantId is auto-derived, cannot be overridden (tenant isolation)
 * - If SP: both userId and tenantId are required (full delegation)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckAccessRequest {

    /**
     * permission action to check in format: resource.action or domain.resource.action
     * examples: device.read, site.write, iam.role.create, iam.user.update
     */
    @NotBlank(message = "action is required")
    @Pattern(regexp = "^[a-z]+\\.[a-z]+(?:\\.[a-z]+)?$", message = "action must be in format: resource.action or domain.resource.action (lowercase)")
    @JsonProperty("action")
    private String action;

    /**
     * target resource id to check access for
     */
    @NotNull(message = "resourceId is required")
    @JsonProperty("resourceId")
    private UUID resourceId;

    /**
     * OPTIONAL: user id to check access for
     *
     * Usage by scenario:
     * - Self-check: null (system uses authenticated user's ID from JWT)
     * - Admin override: provide user ID (requires 'iam.auth.check-access' permission)
     * - Service Principal: required (must provide target user ID)
     *
     * Authorization:
     * - Regular users: userId must be null (self-check only)
     * - IAM admins: can provide userId to check other users in SAME tenant
     * - Service Principals: must provide userId (requires 'iam.authorization.delegate' role)
     */
    @JsonProperty("userId")
    private UUID userId;

    /**
     * OPTIONAL: tenant id for the access check
     *
     * Usage by scenario:
     * - Self-check: null (system derives from JWT -> Graph API -> DB)
     * - Admin override: must be null (system enforces same-tenant restriction)
     * - Service Principal: required (must provide target tenant ID)
     *
     * Tenant isolation:
     * - Regular users: tenantId auto-derived, cannot be overridden
     * - IAM admins: tenantId auto-derived, cannot be overridden (tenant isolation enforced)
     * - Service Principals: must provide tenantId (cross-tenant allowed)
     *
     * Security:
     * - If user provides tenantId different from their own: REJECTED
     * - Cross-tenant checks only allowed for Service Principals with proper role
     */
    @JsonProperty("tenantId")
    private UUID tenantId;
}

