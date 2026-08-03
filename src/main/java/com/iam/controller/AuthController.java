/**
 * qcell
 * authentication and token management controller
 */
package com.iam.controller;

import com.iam.dto.CheckAccessRequest;
import com.iam.dto.CheckAccessResponse;
import com.iam.exception.InvalidRequestException;
import com.iam.exception.InvalidTokenException;
import com.iam.service.AuthService;
import com.iam.service.OpaAuthorizationService;
import com.iam.service.SecurityContextService;
import com.qcell.iam.common.dto.OboTokenRequest;
import com.qcell.iam.common.dto.TokenRequest;
import com.qcell.iam.common.dto.TokenResponse;
import com.qcell.iam.common.dto.TokenValidationResponse;
import com.qcell.iam.security.annotation.RequirePermission;
import com.qcell.iam.security.annotation.RequireRole;
import com.qcell.iam.security.service.PermissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.UUID;

/**
 * rest controller for authentication and token operations.
 * provides endpoints for token validation and service principal token issuance.
 *
 * all azure ad/entra communication is centralized through this service.
 * other backend services call these endpoints instead of calling azure ad directly.
 *
 * @since 1.0.0
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Authentication", description = "token validation and issuance operations")
public class AuthController {

    private final AuthService authService;
    private final OpaAuthorizationService opaAuthorizationService;
    private final SecurityContextService securityContextService;
    private final PermissionService permissionService;

    /**
     * validate jwt token and return enriched user/service principal information.
     *
     * backend services call this endpoint to validate tokens instead of calling azure ad directly.
     * supports both user tokens and service principal tokens.
     *
     * @param authHeader authorization header containing bearer token
     * @return token validation response with enriched user/service principal info
     */
    @Operation(
            summary = "validate jwt token",
            description = "validates jwt token and returns enriched user or service principal information. supports both user tokens and service principal tokens.",
            security = @SecurityRequirement(name = "BearerAuth")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "token validation result",
                    content = @Content(schema = @Schema(implementation = TokenValidationResponse.class)))
    })
    @PostMapping("/validate")
    public ResponseEntity<TokenValidationResponse> validateToken(
            @Parameter(description = "authorization header with bearer token", example = "Bearer eyJ0eXAiOiJKV1QiLCJhbGci...")
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        log.info("validating token");

        // check if authorization header is present
        if (authHeader == null || authHeader.trim().isEmpty()) {
            log.warn("missing authorization header");
            TokenValidationResponse response = TokenValidationResponse.builder()
                    .valid(false)
                    .error("authorization header is required")
                    .build();
            return ResponseEntity.ok(response);
        }

        // extract token from authorization header - validate prefix and strip it
        if (!StringUtils.startsWithIgnoreCase(authHeader, "Bearer ")) {
            TokenValidationResponse response = TokenValidationResponse.builder()
                    .valid(false)
                    .error("malformed Authorization header - must start with 'Bearer '")
                    .build();
            return ResponseEntity.ok(response);
        }
        String token = authHeader.substring("Bearer ".length()).trim();

        // validate token and return enriched info
        TokenValidationResponse response = authService.validateToken(token);

        if (response.getValid()) {
            log.info("token validation successful");
        } else {
            log.warn("token validation failed: {}", response.getError());
        }

        return ResponseEntity.ok(response);
    }

    /**
     * get service principal access token from azure ad.
     *
     * backend services call this endpoint to get tokens for calling other services.
     * iam service acts as a proxy to azure ad token endpoint.
     *
     * @param request token request with client credentials and scope
     * @return token response with access token
     */
    @PostMapping("/token")
    public ResponseEntity<TokenResponse> getServicePrincipalToken(
            @Valid @RequestBody TokenRequest request) {

        log.info("requesting service principal token for scope: {}", request.getScope());

        // get token from azure ad
        TokenResponse response = authService.getServicePrincipalToken(request);

        log.info("service principal token issued successfully");

        return ResponseEntity.ok(response);
    }

    /**
     * exchange user token for downstream service token using on-behalf-of flow.
     *
     * backend services call this endpoint to get tokens for downstream services
     * while preserving the original user's identity and context.
     *
     * performs comprehensive security checks:
     * - validates user token is valid and not expired
     * - validates user token is a user token (not service principal)
     * - validates requesting service credentials
     * - delegates to azure ad for permission checks
     *
     * @param request obo token request with user token, client credentials, and scope
     * @return token response with new token scoped to downstream service
     */
    @PostMapping("/token/obo")
    public ResponseEntity<TokenResponse> getOnBehalfOfToken(
            @Valid @RequestBody OboTokenRequest request) {

        log.info("requesting on-behalf-of token for scope: {}", request.getScope());

        // get obo token from azure ad
        TokenResponse response = authService.getOnBehalfOfToken(request);

        log.info("on-behalf-of token issued successfully");

        return ResponseEntity.ok(response);
    }

    /**
     * check if user has permission to perform action on resource.
     *
     * evaluates hierarchical rbac authorization using opa policy engine.
     * checks user's role assignments, role permissions, and resource hierarchy.
     *
     * SECURITY FIX (PR #35): Now REQUIRES authentication (not in permitAll chain).
     * userId and tenantId are ALWAYS derived from the authenticated JWT in SecurityContext.
     * This prevents unauthenticated authorization oracle attacks.
     *
     * @param request authorization check request (action + resourceId only)
     * @return authorization decision with reason
     */
    @PostMapping("/check-access")
    @Operation(
            summary = "check user authorization",
            description = """
                    evaluates whether a user has permission to perform an action on a resource.

                    uses hierarchical rbac with opa policy evaluation:
                    - checks user's scope assignments (role + resource)
                    - validates role has required permission
                    - applies hierarchical inheritance (parent access grants child access)

                    **SECURITY MODEL - three use cases**:

                    1. **self-check (regular users)**:
                       - omit userId and tenantId from request body
                       - system derives both from authenticated JWT token
                       - no special permission/role required
                       - user can only check their own access

                    2. **admin override (iam admins)**:
                       - include userId in request body to check another user's access
                       - omit tenantId (system enforces same-tenant restriction)
                       - requires 'iam.auth.check-access' permission (assigned to iam-admin role)
                       - admin can only check users in their own tenant (tenant isolation enforced)

                    3. **service principal delegation**:
                       - include both userId and tenantId in request body
                       - requires 'iam.authorization.delegate' azure entra app role
                       - can check any user in any tenant (cross-tenant allowed)

                    **example request (self-check)**:
                    ```json
                    {
                      "action": "device.read",
                      "resourceId": "789e4567-e89b-12d3-a456-426614174000"
                    }
                    ```

                    **example request (admin override)**:
                    ```json
                    {
                      "userId": "123e4567-e89b-12d3-a456-426614174000",
                      "action": "device.read",
                      "resourceId": "789e4567-e89b-12d3-a456-426614174000"
                    }
                    ```

                    **example request (service principal)**:
                    ```json
                    {
                      "userId": "123e4567-e89b-12d3-a456-426614174000",
                      "tenantId": "456e4567-e89b-12d3-a456-426614174000",
                      "action": "device.read",
                      "resourceId": "789e4567-e89b-12d3-a456-426614174000"
                    }
                    ```

                    **example response (allowed)**:
                    ```json
                    {
                      "allowed": true,
                      "userId": "123e4567-e89b-12d3-a456-426614174000",
                      "action": "device.read",
                      "resourceId": "789e4567-e89b-12d3-a456-426614174000",
                      "tenantId": "456e4567-e89b-12d3-a456-426614174000",
                      "reason": "access granted",
                      "timestamp": "2024-01-15T10:30:00Z"
                    }
                    ```

                    **example response (denied)**:
                    ```json
                    {
                      "allowed": false,
                      "userId": "123e4567-e89b-12d3-a456-426614174000",
                      "action": "device.write",
                      "resourceId": "789e4567-e89b-12d3-a456-426614174000",
                      "tenantId": "456e4567-e89b-12d3-a456-426614174000",
                      "reason": "user roles do not have the required permission",
                      "timestamp": "2024-01-15T10:30:00Z"
                    }
                    ```
                    """
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "authorization decision returned",
                    content = @Content(schema = @Schema(implementation = CheckAccessResponse.class))),
            @ApiResponse(responseCode = "400", description = "invalid request"),
            @ApiResponse(responseCode = "401", description = "unauthorized - invalid or missing token"),
            @ApiResponse(responseCode = "404", description = "resource not found")
    })
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<CheckAccessResponse> checkAccess(@Valid @RequestBody CheckAccessRequest request) {

        // SECURITY MODEL:
        // 1. Self-check: Any authenticated user can check their own access (no permission/role needed)
        // 2. Admin override: Requires 'iam.auth.check-access' permission (assigned to iam-admin role)
        // 3. Service Principal: Requires 'iam.authorization.delegate' Azure Entra app role

        boolean isServicePrincipal = securityContextService.isServicePrincipal();
        UUID authenticatedUserId = securityContextService.getUserId();
        UUID authenticatedTenantId = securityContextService.getCustomerId();

        // Determine final userId and tenantId based on security model
        UUID finalUserId;
        UUID finalTenantId;

        // CASE 1: Service Principal (can delegate to any user in any tenant)
        if (isServicePrincipal) {
            log.debug("Service principal token detected");

            // Service principals checking other users must have the delegation role
            // Role is enforced via Azure Entra ID app role assignment: 'iam.authorization.delegate'
            if (!securityContextService.hasRole("iam.authorization.delegate")) {
                throw new InvalidRequestException(
                    "Service principal does not have required role: iam.authorization.delegate"
                );
            }

            // For service principals checking other users, userId is required
            if (request.getUserId() != null) {
                finalUserId = request.getUserId();

                // Service principals MUST provide tenantId when checking other users
                if (request.getTenantId() == null) {
                    throw new InvalidRequestException(
                        "Service principals must provide tenantId when checking access for a specific user"
                    );
                }
                finalTenantId = request.getTenantId();

                log.info("Service principal checking access for userId={}, tenantId={}",
                         finalUserId, finalTenantId);
            } else {
                // Service principal checking without userId is not supported
                throw new InvalidRequestException(
                    "Service principals must provide userId for access checks"
                );
            }
        }
        // CASE 2: Regular user or IAM admin
        else {
            // For users, tenantId is ALWAYS derived from SecurityContext (cannot be overridden)
            finalTenantId = authenticatedTenantId;

            if (finalTenantId == null) {
                throw new InvalidTokenException(
                    "tenantId not found - ensure user exists in database with tenant assignment"
                );
            }

            // Check if user is trying to override tenantId (not allowed for non-SP)
            if (request.getTenantId() != null && !request.getTenantId().equals(finalTenantId)) {
                throw new InvalidRequestException(
                    "Cannot specify tenantId different from authenticated user's tenant. " +
                    "Cross-tenant checks are only allowed for service principals."
                );
            }

            // Determine userId: self-check or admin override
            if (request.getUserId() != null) {
                // Admin checking another user - requires 'iam.auth.check-access' permission
                // This permission will be assigned to the iam-admin role in the database
                checkAdminPermission();

                log.info("Admin override: checking access for userId={}", request.getUserId());
                finalUserId = request.getUserId();

                // Note: Tenant isolation is enforced by using finalTenantId from SecurityContext
                // Admin can only check users in their own tenant
            } else {
                // Self-check - no permission required, any authenticated user can check their own access
                finalUserId = authenticatedUserId;

                if (finalUserId == null) {
                    throw new InvalidTokenException(
                        "user not found in database for the authenticated token"
                    );
                }

                log.debug("Self-check: userId={}", finalUserId);
            }
        }

        log.info("Checking access: userId={}, action={}, resourceId={}, tenantId={}",
                 finalUserId, request.getAction(), request.getResourceId(), finalTenantId);

        // Evaluate authorization using OPA
        OpaAuthorizationService.AuthorizationDecision decision = opaAuthorizationService.checkAccess(
                finalUserId,
                request.getAction(),
                request.getResourceId(),
                finalTenantId
        );

        // Build response
        CheckAccessResponse response = CheckAccessResponse.builder()
                .allowed(decision.isAllowed())
                .userId(finalUserId)
                .action(request.getAction())
                .resourceId(request.getResourceId())
                .tenantId(finalTenantId)
                .reason(decision.getReason())
                .timestamp(Instant.now().toString())
                .build();

        log.info("Access check result: allowed={}, reason={}", decision.isAllowed(), decision.getReason());

        return ResponseEntity.ok(response);
    }

    /**
     * check if the current user has the 'iam.auth.check-access' permission required for admin override.
     * this permission allows IAM admins to check access for other users in their tenant.
     *
     * @throws AccessDeniedException if the user does not have the required permission
     */
    private void checkAdminPermission() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("user not authenticated");
        }

        if (!permissionService.hasPermission(authentication, "iam.auth.check-access")) {
            throw new AccessDeniedException(
                "insufficient permissions. checking other users' access requires 'iam.auth.check-access' permission"
            );
        }
    }
}

