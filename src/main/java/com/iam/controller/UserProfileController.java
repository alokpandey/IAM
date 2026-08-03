package com.iam.controller;

import com.iam.service.SecurityContextService;
import com.iam.service.UserManagementService;
import com.qcell.iam.common.dto.UserRequest;
import com.qcell.iam.common.dto.UserResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * User Profile Controller - Self-service endpoints for authenticated users
 * 
 * These endpoints allow users to manage their OWN profile using OAuth user authentication.
 * This is the correct use case for OAuth Authorization Code Flow with user consent.
 * 
 * Use cases:
 * - User reads their own profile
 * - User updates their own profile (phone, job title, etc.)
 * - User views their own activity/audit logs
 * 
 * Scopes required:
 * - profile.read: Read own profile
 * - profile.write: Update own profile
 */
@RestController
@RequestMapping("/profile")
@RequiredArgsConstructor
@Slf4j
public class UserProfileController {

    private final UserManagementService userManagementService;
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
     * Get current user's profile
     *
     * OAuth Scope: profile.read
     *
     * Example: User signs in and app requests permission to "Read your profile"
     * User consents, and app can call this endpoint to get user's own data
     *
     * For demo purposes, accepts optional email parameter when using service principal token
     */
    @GetMapping("/me")
    public ResponseEntity<UserResponse> getMyProfile(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) UUID tenantId) {

        // for demo: allow email to be passed as parameter when using service principal
        String userEmail = email != null ? email : securityContextService.getUserEmail();
        UUID effectiveTenantId = resolveTenantId(tenantId);

        log.info("User {} requesting their own profile", userEmail);

        UserResponse response = userManagementService.getUserByEmail(userEmail, effectiveTenantId);
        return ResponseEntity.ok(response);
    }

    /**
     * Update current user's profile
     *
     * OAuth Scope: profile.write
     *
     * Example: User wants to update their phone number or job title
     * App requests permission to "Update your profile"
     * User consents, and app can call this endpoint
     *
     * Note: Users can only update certain fields (phone, job title, etc.)
     * They cannot change email, roles, or customer assignment
     *
     * For demo purposes, accepts optional email parameter when using service principal token
     */
    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateMyProfile(
            @Valid @RequestBody UserProfileUpdateRequest request,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) UUID tenantId) {

        // for demo: allow email to be passed as parameter when using service principal
        String userEmail = email != null ? email : securityContextService.getUserEmail();
        UUID effectiveTenantId = resolveTenantId(tenantId);

        log.info("User {} updating their own profile", userEmail);

        // Get current user
        UserResponse currentUser = userManagementService.getUserByEmail(userEmail, effectiveTenantId);

        // create update request with only allowed fields (email, displayName, accountEnabled)
        UserRequest updateRequest = UserRequest.builder()
                .email(currentUser.getEmail()) // cannot change email
                .displayName(request.getDisplayName() != null ? request.getDisplayName() : currentUser.getDisplayName())
                .accountEnabled(currentUser.getAccountEnabled()) // cannot change account status
                .build();

        // TODO: Update this once UserResponse.databaseId is changed to String
        UUID userId = UUID.fromString(currentUser.getId());
        UserResponse response = userManagementService.updateUser(
                userId,
                updateRequest,
                effectiveTenantId,
                userEmail
        );
        
        return ResponseEntity.ok(response);
    }

    /**
     * Change current user's password
     * 
     * OAuth Scope: profile.write
     * 
     * Example: User wants to change their password
     * App requests permission to "Update your profile"
     * User consents, and app can call this endpoint
     */
    @PostMapping("/me/change-password")
    public ResponseEntity<Void> changeMyPassword(@Valid @RequestBody ChangePasswordRequest request) {
        String userEmail = securityContextService.getUserEmail();
        
        log.info("User {} requesting password change", userEmail);
        
        // TODO: Implement password change logic
        // This would call Graph API to update the user's password
        
        return ResponseEntity.noContent().build();
    }

    /**
     * Get current user's activity logs
     *
     * OAuth Scope: profile.read
     *
     * Example: User wants to see their recent activity
     * App requests permission to "Read your profile"
     * User consents, and app can show user's audit trail
     */
    @GetMapping("/me/activity")
    public ResponseEntity<?> getMyActivity() {
        String userEmail = securityContextService.getUserEmail();
        UUID tenantId = securityContextService.getCustomerId();

        log.info("User {} requesting their activity logs", userEmail);

        // TODO: Implement activity log retrieval
        // This would query audit logs for the current user

        return ResponseEntity.ok().build();
    }

    /**
     * request to represent a user profile update.
     * only includes fields stored in fabric database security.Users table.
     * detailed user fields (givenName, surname, etc.) are managed by azure ad only.
     */
    public static class UserProfileUpdateRequest {
        private String displayName;

        // getter and setter
        public String getDisplayName() { return displayName; }
        public void setDisplayName(String displayName) { this.displayName = displayName; }
    }

    /**
     * Request to represent a password change
     */
    public static class ChangePasswordRequest {
        private String currentPassword;
        private String newPassword;

        // Getters and setters
        public String getCurrentPassword() { return currentPassword; }
        public void setCurrentPassword(String currentPassword) { this.currentPassword = currentPassword; }
        
        public String getNewPassword() { return newPassword; }
        public void setNewPassword(String newPassword) { this.newPassword = newPassword; }
    }
}

