package com.iam.service;

import com.iam.entity.User;
import com.iam.repository.UserRepository;
import com.qcell.iam.common.dto.UserResponse;
import com.qcell.iam.graph.service.UserGraphService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * qcell
 * service to extract security context information from jwt token
 * extracts tenant id, user id, and other claims for tenant isolation
 * implements fallback mechanism: jwt -> graph api -> database
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SecurityContextService {

    private final UserRepository userRepository;
    private final UserGraphService userGraphService;

    /**
     * get tenant id from jwt token extension attribute
     * this is critical for tenant isolation
     *
     * REQUIREMENTS:
     * - All user tokens MUST contain extn.customerId claim (configured via optional claims)
     * - Service principal tokens do NOT have extension attributes (returns null)
     * - No fallback to Graph API or database (performance + security)
     *
     * returns null for service principal tokens (client credentials flow)
     */
    public UUID getCustomerId() {
        Jwt jwt = getJwt();

        // check if this is a service principal (client credentials flow)
        if (isServicePrincipal(jwt)) {
            log.debug("Service principal token detected - tenantId not available");
            return null;
        }

        // extract tenant id from jwt extension attribute
        UUID tenantId = extractTenantIdFromJwt(jwt);

        if (tenantId != null) {
            return tenantId;
        }

        // User token without tenantId is an error condition
        // All users must be onboarded with a tenantId
        String objectId = jwt.getClaimAsString("oid");
        String email = getUserEmail();
        log.error("User token missing tenantId - user not properly onboarded. oid={}, email={}", objectId, email);
        throw new RuntimeException("User missing tenantId. Please contact support to complete user onboarding.");
    }

    /**
     * extract tenant id from jwt extension attributes
     * NOTE: Only available for user tokens, not service principal tokens
     */
    private UUID extractTenantIdFromJwt(Jwt jwt) {
        // try optional claims format first (configured via Azure AD optional claims)
        String tenantIdStr = jwt.getClaimAsString("extn.customerId");

        // fallback to full extension attribute name (tenantId)
        if (tenantIdStr == null || tenantIdStr.isEmpty()) {
            tenantIdStr = jwt.getClaimAsString("extension_bca3e3f4473a49da96316e7b3aba7b4a_tenantId");
        }

        // fallback to customerId for backwards compatibility
        if (tenantIdStr == null || tenantIdStr.isEmpty()) {
            tenantIdStr = jwt.getClaimAsString("extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId");
        }

        // fallback to short name for backwards compatibility
        if (tenantIdStr == null || tenantIdStr.isEmpty()) {
            tenantIdStr = jwt.getClaimAsString("extension_tenantId");
        }

        if (tenantIdStr == null || tenantIdStr.isEmpty()) {
            tenantIdStr = jwt.getClaimAsString("extension_customerId");
        }

        if (tenantIdStr == null || tenantIdStr.isEmpty()) {
            return null;
        }

        try {
            return UUID.fromString(tenantIdStr);
        } catch (IllegalArgumentException e) {
            log.error("Invalid tenant ID format in JWT token: {}", tenantIdStr);
            throw new RuntimeException("Invalid tenant ID in token. Access denied.");
        }
    }

    /**
     * query graph api for tenant id using azure ad object id
     */
    private UUID queryGraphApiForTenantId(String objectId) {
        try {
            log.debug("Querying Graph API for tenant ID using oid: {}", objectId);

            UserResponse graphUser = userGraphService.getUserById(objectId);

            if (graphUser != null && graphUser.getExtensionAttributes() != null) {
                // extension mapper maps customerId to tenantId
                String tenantIdStr = graphUser.getExtensionAttributes().get("tenantId");

                if (tenantIdStr != null && !tenantIdStr.isEmpty()) {
                    try {
                        UUID tenantId = UUID.fromString(tenantIdStr);
                        log.info("Retrieved tenant ID from Graph API for user {}: {}", objectId, tenantId);
                        return tenantId;
                    } catch (IllegalArgumentException e) {
                        log.warn("Invalid tenantId format from Graph API: {}", tenantIdStr);
                    }
                }
            }

            log.debug("Tenant ID not found in Graph API extension attributes for user: {}", objectId);
            return null;

        } catch (Exception e) {
            log.error("Error querying Graph API for tenant ID for user {}: {}", objectId, e.getMessage());
            return null;
        }
    }

    /**
     * query database for tenant id using azure ad object id
     */
    private UUID queryDatabaseForTenantId(String objectId) {
        try {
            UUID objectIdUuid = UUID.fromString(objectId);
            User user = userRepository.findByIdentityProviderObjectId(objectIdUuid)
                    .orElse(null);

            if (user != null) {
                log.debug("Retrieved tenant ID from database for user {}: {}", objectId, user.getTenantId());
                return user.getTenantId();
            }

            return null;
        } catch (Exception e) {
            log.error("Error querying database for tenant ID for user {}: {}", objectId, e.getMessage());
            return null;
        }
    }

    /**
     * check if the token is from a service principal (client credentials flow)
     */
    public boolean isServicePrincipal() {
        Jwt jwt = getJwt();
        return isServicePrincipal(jwt);
    }

    private boolean isServicePrincipal(Jwt jwt) {
        // service principal tokens have 'oid' but no 'preferred_username' or 'upn'
        String oid = jwt.getClaimAsString("oid");
        String preferredUsername = jwt.getClaimAsString("preferred_username");
        String upn = jwt.getClaimAsString("upn");

        return oid != null && preferredUsername == null && upn == null;
    }

    /**
     * get user email from jwt token
     * returns "system" for service principal tokens
     */
    public String getUserEmail() {
        Jwt jwt = getJwt();

        // check if this is a service principal
        if (isServicePrincipal(jwt)) {
            // for service principals, return app display name or "system"
            String appDisplayName = jwt.getClaimAsString("app_displayname");
            if (appDisplayName != null && !appDisplayName.isEmpty()) {
                return appDisplayName;
            }
            return "system";
        }

        // try preferred_username first (usually email)
        String email = jwt.getClaimAsString("preferred_username");
        if (email != null && !email.isEmpty()) {
            return email.toLowerCase(); // normalize to lowercase for case-insensitive matching
        }

        // fallback to upn (user principal name)
        email = jwt.getClaimAsString("upn");
        if (email != null && !email.isEmpty()) {
            return email.toLowerCase(); // normalize to lowercase for case-insensitive matching
        }

        // fallback to email claim
        email = jwt.getClaimAsString("email");
        if (email != null && !email.isEmpty()) {
            return email;
        }

        log.error("User email not found in JWT token");
        throw new RuntimeException("User email not found in token");
    }

    /**
     * get azure ad object id from jwt token
     */
    public String getAzureAdObjectId() {
        Jwt jwt = getJwt();
        
        // oid claim contains azure ad object id
        String objectId = jwt.getClaimAsString("oid");
        
        if (objectId == null || objectId.isEmpty()) {
            log.error("Azure AD object ID not found in JWT token");
            throw new RuntimeException("Azure AD object ID not found in token");
        }

        return objectId;
    }

    /**
     * get user display name from jwt token
     */
    public String getUserDisplayName() {
        Jwt jwt = getJwt();
        
        String name = jwt.getClaimAsString("name");
        if (name != null && !name.isEmpty()) {
            return name;
        }

        // fallback to email
        return getUserEmail();
    }

    /**
     * get user id from database by looking up azure ad object id
     * returns null for service principals
     */
    public UUID getUserId() {
        // check if this is a service principal
        if (isServicePrincipal()) {
            log.debug("Service principal detected - no user id available");
            return null;
        }

        try {
            String azureAdObjectId = getAzureAdObjectId();
            UUID objectIdUuid = UUID.fromString(azureAdObjectId);

            // look up user in database by azure ad object id
            User user = userRepository.findByIdentityProviderObjectId(objectIdUuid)
                    .orElse(null);

            if (user == null) {
                log.warn("User not found in database for Azure AD object ID: {}", azureAdObjectId);
                return null;
            }

            return user.getUserId();
        } catch (IllegalArgumentException e) {
            // Invalid UUID format from token - this is a data issue, not infrastructure
            log.warn("Invalid object ID format in token: {}", e.getMessage());
            return null;
        } catch (Exception e) {
            // Infrastructure errors (database connection, etc.) should propagate
            log.error("Infrastructure error getting user id from security context: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to retrieve user ID due to infrastructure error", e);
        }
    }

    /**
     * check if user has specific role
     */
    public boolean hasRole(String role) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }

        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_" + role) ||
                                      authority.getAuthority().equals(role));
    }

    /**
     * get jwt token from security context
     */
    private Jwt getJwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        if (authentication == null) {
            log.error("No authentication found in security context");
            throw new RuntimeException("Not authenticated");
        }

        if (!(authentication.getPrincipal() instanceof Jwt)) {
            log.error("Principal is not a JWT token");
            throw new RuntimeException("Invalid authentication type");
        }

        return (Jwt) authentication.getPrincipal();
    }
}

