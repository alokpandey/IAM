package com.iam.controller;

import com.iam.dto.*;
import com.iam.exception.InvalidRequestException;
import com.iam.exception.InvalidTokenException;
import com.iam.service.OpaAuthorizationService;
import com.iam.service.SecurityContextService;
import com.qcell.iam.security.annotation.RequirePermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * qcell
 * rest controller for authorization checks
 * provides endpoints for single and batch authorization checks
 * service principals require iam.authorization.check permission
 * users can check their own permissions without special permissions
 */
@RestController
@RequestMapping("/authorize")
@RequiredArgsConstructor
@Slf4j
public class AuthorizationController {

    private final OpaAuthorizationService opaAuthorizationService;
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
     * check if user is authorized to perform action on resource
     * note: no permission check on this endpoint to avoid circular dependency
     * this endpoint is the source of truth for authorization decisions
     *
     * @param request authorization check request
     * @param tenantId tenant id from header or query param
     * @return authorization decision
     */
    @PostMapping("/check")
    public ResponseEntity<AuthorizationCheckResponse> checkAuthorization(
            @Valid @RequestBody AuthorizationCheckRequest request,
            @RequestParam(required = false) UUID tenantId) {

        UUID effectiveTenantId = resolveTenantId(tenantId);
        log.info("authorization check: userId={}, resourceId={}, action={}, tenantId={}",
                request.getUserId(), request.getResourceId(), request.getAction(), effectiveTenantId);

        OpaAuthorizationService.AuthorizationDecision decision = opaAuthorizationService.checkAccess(
                request.getUserId(),
                request.getAction(),
                request.getResourceId(),
                effectiveTenantId
        );

        AuthorizationCheckResponse response = AuthorizationCheckResponse.builder()
                .userId(request.getUserId())
                .resourceId(request.getResourceId())
                .action(request.getAction())
                .allowed(decision.isAllowed())
                .reason(decision.getReason())
                .build();

        return ResponseEntity.ok(response);
    }

    /**
     * batch authorization check for multiple resource-action pairs
     * more efficient than multiple individual requests
     * note: no permission check on this endpoint to avoid circular dependency
     *
     * @param request batch authorization check request
     * @param tenantId tenant id from query param
     * @return batch authorization results
     */
    @PostMapping("/check-batch")
    public ResponseEntity<BatchAuthorizationCheckResponse> checkAuthorizationBatch(
            @Valid @RequestBody BatchAuthorizationCheckRequest request,
            @RequestParam(required = false) UUID tenantId) {

        UUID effectiveTenantId = resolveTenantId(tenantId);
        log.info("batch authorization check: userId={}, checks={}, tenantId={}",
                request.getUserId(), request.getChecks().size(), effectiveTenantId);

        // convert request to service format
        List<OpaAuthorizationService.ResourceActionCheck> checks = new ArrayList<>();
        for (BatchAuthorizationCheckRequest.ResourceActionPair pair : request.getChecks()) {
            checks.add(new OpaAuthorizationService.ResourceActionCheck(
                    pair.getResourceId(),
                    pair.getAction()
            ));
        }

        // perform batch check
        Map<String, OpaAuthorizationService.AuthorizationDecision> decisions =
                opaAuthorizationService.checkAccessBatch(request.getUserId(), checks, effectiveTenantId);

        // convert results to response format
        List<BatchAuthorizationCheckResponse.AuthorizationResult> results = new ArrayList<>();
        for (BatchAuthorizationCheckRequest.ResourceActionPair pair : request.getChecks()) {
            String key = pair.getResourceId() + ":" + pair.getAction();
            OpaAuthorizationService.AuthorizationDecision decision = decisions.get(key);

            results.add(BatchAuthorizationCheckResponse.AuthorizationResult.builder()
                    .resourceId(pair.getResourceId())
                    .action(pair.getAction())
                    .allowed(decision.isAllowed())
                    .reason(decision.getReason())
                    .build());
        }

        BatchAuthorizationCheckResponse response = BatchAuthorizationCheckResponse.builder()
                .userId(request.getUserId())
                .results(results)
                .build();

        return ResponseEntity.ok(response);
    }

    /**
     * get all permissions for the authenticated user
     * no special permission required (self-service)
     */
    @GetMapping("/permissions/me")
    public ResponseEntity<List<String>> getMyPermissions(
            @RequestParam(required = false) UUID tenantId) {
        UUID userId = securityContextService.getUserId();

        if (userId == null) {
            throw new InvalidTokenException("user id not found in security context");
        }

        UUID effectiveTenantId = resolveTenantId(tenantId);
        log.info("Getting permissions for current user {}", userId);

        List<String> permissions = opaAuthorizationService.getUserPermissions(userId, effectiveTenantId);

        return ResponseEntity.ok(permissions);
    }

    /**
     * get all permissions for a specific user
     * note: no permission check - users can check their own permissions (self-service)
     * admins can check other users' permissions
     */
    @GetMapping("/permissions/{userId}")
    public ResponseEntity<List<String>> getUserPermissions(
            @PathVariable UUID userId,
            @RequestParam(required = false) UUID tenantId) {

        UUID effectiveTenantId = resolveTenantId(tenantId);
        log.info("Getting permissions for user {}", userId);

        List<String> permissions = opaAuthorizationService.getUserPermissions(userId, effectiveTenantId);

        return ResponseEntity.ok(permissions);
    }
}

