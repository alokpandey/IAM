package com.iam.service;

import com.iam.entity.User;
import com.iam.exception.ResourceNotFoundException;
import com.iam.exception.SyncException;
import com.iam.repository.UserRepository;
import com.qcell.iam.common.dto.UserRequest;
import com.qcell.iam.common.dto.UserResponse;
import com.qcell.iam.graph.service.UserGraphService;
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
 * user management service implementing dual-write pattern
 * writes to both local database and azure ad
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserManagementService {

    private final UserRepository userRepository;
    private final UserGraphService userGraphService;
    private final AuditService auditService;

    /**
     * create user with dual-write pattern
     * step 1: create in local db with sync_status = pending
     * step 2: create in azure ad
     * step 3: update local db with azure ad object id and sync_status = synced
     */
    @Transactional
    public UserResponse createUser(UserRequest request, UUID tenantId, String createdBy) {
        log.info("Creating user {} for tenant {}", request.getEmail(), tenantId);

        // step 1: create user in azure ad first with tenantId extension attribute
        log.info("Creating user {} in Azure AD with tenantId {}", request.getEmail(), tenantId);
        UserResponse azureUser;
        try {
            azureUser = userGraphService.createUser(request, tenantId.toString());
            log.info("User {} created in Azure AD successfully. Object ID: {}", request.getEmail(), azureUser.getId());
        } catch (Exception e) {
            log.error("Failed to create user {} in Azure AD: {}", request.getEmail(), e.getMessage(), e);
            throw new SyncException("Failed to create user in Azure AD: " + e.getMessage(), e);
        }

        // step 2: save user to local database with azure ad object id and synced status
        User user = User.builder()
                .tenantId(tenantId)
                .email(request.getEmail())
                .displayName(request.getDisplayName())
                .accountEnabled(request.getAccountEnabled() != null ? request.getAccountEnabled() : true)
                .identityProviderObjectId(UUID.fromString(azureUser.getId()))
                .identityProviderSyncStatus("SYNCED")
                .identityProviderLastSyncedAt(LocalDateTime.now())
                .createdBy(createdBy)
                .updatedBy(createdBy)
                .build();

        user = userRepository.save(user);
        log.info("User {} saved to database with id {} and sync_status=SYNCED", user.getEmail(), user.getUserId());

        // audit log for user creation
        auditService.logUserCreation(tenantId, user.getUserId(), createdBy, "User created in Azure AD and database");
        auditService.logUserSync(tenantId, user.getUserId(), createdBy, "User synced with Azure AD", true);

        return mapToUserResponse(user);
    }

    /**
     * get user by id with tenant isolation
     * fetches extension attributes from azure ad if user is synced
     */
    public UserResponse getUserById(UUID userId, UUID tenantId) {
        log.info("Getting user {} for tenant {}", userId, tenantId);

        User user = userRepository.findByIdAndCustomerId(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found or access denied"));

        UserResponse response = mapToUserResponse(user);

        log.info("User {} - identityProviderObjectId: {}, syncStatus: {}",
                userId, user.getIdentityProviderObjectId(), user.getIdentityProviderSyncStatus());

        // fetch extension attributes from azure ad if user is synced
        if (user.getIdentityProviderObjectId() != null && "SYNCED".equals(user.getIdentityProviderSyncStatus())) {
            try {
                log.info("Fetching extension attributes from Azure AD for user {}", userId);
                UserResponse azureUser = userGraphService.getUserById(user.getIdentityProviderObjectId().toString());
                log.info("Azure AD response - extensionAttributes: {}", azureUser.getExtensionAttributes());
                // merge extension attributes from azure ad
                if (azureUser.getExtensionAttributes() != null) {
                    response.setExtensionAttributes(azureUser.getExtensionAttributes());
                    log.info("Merged extension attributes for user {}", userId);
                }
            } catch (Exception e) {
                log.warn("Failed to fetch extension attributes from Azure AD for user {}: {}",
                        userId, e.getMessage());
                // continue without extension attributes
            }
        } else {
            log.info("Skipping Azure AD fetch - user {} not synced or missing Azure AD object ID", userId);
        }

        return response;
    }

    /**
     * get user by email with tenant isolation
     * fetches extension attributes from azure ad if user is synced
     */
    public UserResponse getUserByEmail(String email, UUID tenantId) {
        log.info("Getting user by email {} for tenant {}", email, tenantId);

        User user = userRepository.findByEmailAndCustomerId(email, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found or access denied"));

        UserResponse response = mapToUserResponse(user);

        // fetch extension attributes from azure ad if user is synced
        if (user.getIdentityProviderObjectId() != null && "SYNCED".equals(user.getIdentityProviderSyncStatus())) {
            try {
                UserResponse azureUser = userGraphService.getUserById(user.getIdentityProviderObjectId().toString());
                // merge extension attributes from azure ad
                if (azureUser.getExtensionAttributes() != null) {
                    response.setExtensionAttributes(azureUser.getExtensionAttributes());
                }
            } catch (Exception e) {
                log.warn("Failed to fetch extension attributes from Azure AD for user {}: {}",
                        email, e.getMessage());
                // continue without extension attributes
            }
        }

        return response;
    }

    /**
     * get all users for a tenant
     * fetches extension attributes from azure ad for synced users
     */
    public List<UserResponse> getAllUsers(UUID tenantId) {
        log.info("Getting all users for tenant {}", tenantId);

        List<User> users = userRepository.findAllByCustomerId(tenantId);
        return users.stream()
                .map(user -> {
                    UserResponse response = mapToUserResponse(user);

                    // fetch extension attributes from azure ad if user is synced
                    if (user.getIdentityProviderObjectId() != null && "SYNCED".equals(user.getIdentityProviderSyncStatus())) {
                        try {
                            UserResponse azureUser = userGraphService.getUserById(user.getIdentityProviderObjectId().toString());
                            // merge extension attributes from azure ad
                            if (azureUser.getExtensionAttributes() != null) {
                                response.setExtensionAttributes(azureUser.getExtensionAttributes());
                            }
                        } catch (Exception e) {
                            log.warn("Failed to fetch extension attributes from Azure AD for user {}: {}",
                                    user.getUserId(), e.getMessage());
                            // continue without extension attributes
                        }
                    }

                    return response;
                })
                .collect(Collectors.toList());
    }

    /**
     * get active users for a tenant
     */
    public List<UserResponse> getActiveUsers(UUID tenantId) {
        log.info("Getting active users for tenant {}", tenantId);

        List<User> users = userRepository.findActiveByCustomerId(tenantId);
        return users.stream()
                .map(this::mapToUserResponse)
                .collect(Collectors.toList());
    }

    /**
     * update user with dual-write pattern
     */
    @Transactional
    public UserResponse updateUser(UUID userId, UserRequest request, UUID tenantId, String updatedBy) {
        log.info("Updating user {} for tenant {}", userId, tenantId);

        // find user with tenant isolation
        User user = userRepository.findByIdAndCustomerId(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found or access denied"));

        // update local database first
        updateUserFields(user, request);
        user.setUpdatedBy(updatedBy);
        user.setIdentityProviderSyncStatus("PENDING");
        user = userRepository.save(user);

        log.info("User {} updated in database with sync_status=PENDING", user.getUserId());

        // audit log for user update in db
        auditService.logUserUpdate(tenantId, user.getUserId(), updatedBy, "User updated in database");

        try {
            // update in azure ad
            if (user.getIdentityProviderObjectId() != null) {
                // ensure tenantId is in extension attributes
                // extension attributes removed from DTO - no longer needed
                log.info("Updating user {} in Azure AD", user.getIdentityProviderObjectId());
                userGraphService.updateUser(user.getIdentityProviderObjectId().toString(), request);

                // update sync status
                user.setIdentityProviderSyncStatus("SYNCED");
                user.setIdentityProviderLastSyncedAt(LocalDateTime.now());
                user = userRepository.save(user);

                log.info("User {} synced with Azure AD successfully", user.getUserId());

                // audit log for successful sync
                auditService.logUserSync(tenantId, user.getUserId(), updatedBy, "User update synced with Azure AD", true);
            }

            return mapToUserResponse(user);

        } catch (Exception e) {
            log.error("Failed to update user {} in Azure AD: {}", user.getIdentityProviderObjectId(), e.getMessage(), e);

            user.setIdentityProviderSyncStatus("FAILED");
            userRepository.save(user);

            // audit log for failed sync
            auditService.logUserSync(tenantId, user.getUserId(), updatedBy, "Failed to sync update with Azure AD: " + e.getMessage(), false);

            throw new SyncException("User updated in database but failed to sync with Azure AD", e);
        }
    }

    /**
     * delete user with dual-write pattern (soft delete)
     */
    @Transactional
    public void deleteUser(UUID userId, UUID tenantId, String deletedBy) {
        log.info("Deleting user {} for tenant {}", userId, tenantId);

        // find user with tenant isolation
        User user = userRepository.findByIdAndCustomerId(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found or access denied"));

        // soft delete in local database
        user.setDeletedAtUTC(LocalDateTime.now());
        user.setIsDeleted(true);
        user.setAccountEnabled(false);
        user.setUpdatedBy(deletedBy);
        user.setIdentityProviderSyncStatus("PENDING");
        user = userRepository.save(user);

        log.info("User {} soft deleted in database", user.getUserId());

        // audit log for user deletion in db
        auditService.logUserDeletion(tenantId, user.getUserId(), deletedBy, "User soft deleted in database");

        try {
            // delete in azure ad
            if (user.getIdentityProviderObjectId() != null) {
                log.info("Deleting user {} in Azure AD", user.getIdentityProviderObjectId());
                userGraphService.deleteUser(user.getIdentityProviderObjectId().toString());

                // update sync status
                user.setIdentityProviderSyncStatus("SYNCED");
                user.setIdentityProviderLastSyncedAt(LocalDateTime.now());
                userRepository.save(user);

                log.info("User {} deletion synced with Azure AD successfully", user.getUserId());

                // audit log for successful sync
                auditService.logUserSync(tenantId, user.getUserId(), deletedBy, "User deletion synced with Azure AD", true);
            }

        } catch (Exception e) {
            // check if user is already deleted from azure ad (404 not found or does not exist)
            String errorMessage = e.getMessage() != null ? e.getMessage().toLowerCase() : "";
            if (errorMessage.contains("not found") || errorMessage.contains("does not exist")) {
                log.warn("User {} already deleted from Azure AD, marking as synced", user.getIdentityProviderObjectId());

                // update sync status as synced since user is already deleted
                user.setIdentityProviderSyncStatus("SYNCED");
                user.setIdentityProviderLastSyncedAt(LocalDateTime.now());
                userRepository.save(user);

                // audit log for already deleted
                auditService.logUserSync(tenantId, user.getUserId(), deletedBy, "User already deleted from Azure AD", true);
                return;
            }

            log.error("Failed to delete user {} in Azure AD: {}", user.getIdentityProviderObjectId(), e.getMessage(), e);

            user.setIdentityProviderSyncStatus("FAILED");
            userRepository.save(user);

            // audit log for failed sync
            auditService.logUserSync(tenantId, user.getUserId(), deletedBy, "Failed to sync deletion with Azure AD: " + e.getMessage(), false);

            throw new SyncException("User deleted in database but failed to sync with Azure AD", e);
        }
    }

    /**
     * retry failed sync for a user
     */
    @Transactional
    public UserResponse retrySync(UUID userId, UUID tenantId, String retryBy) {
        log.info("Retrying sync for user {} in tenant {}", userId, tenantId);

        User user = userRepository.findByIdAndCustomerId(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found or access denied"));

        if (!"FAILED".equals(user.getIdentityProviderSyncStatus())) {
            throw new IllegalStateException("User is not in FAILED sync status");
        }

        // retry logic based on whether user exists in azure ad
        try {
            if (user.getIdentityProviderObjectId() == null) {
                // user was never created in azure ad, create it now
                UserRequest request = buildUserRequestFromEntity(user);
                UserResponse azureUser = userGraphService.createUser(request);

                user.setIdentityProviderObjectId(UUID.fromString(azureUser.getId()));
            } else {
                // user exists in azure ad, update it
                UserRequest request = buildUserRequestFromEntity(user);
                userGraphService.updateUser(user.getIdentityProviderObjectId().toString(), request);
            }

            user.setIdentityProviderSyncStatus("SYNCED");
            user.setIdentityProviderLastSyncedAt(LocalDateTime.now());
            user.setUpdatedBy(retryBy);
            user = userRepository.save(user);

            log.info("User {} sync retry successful", user.getUserId());
            auditService.logUserSync(tenantId, user.getUserId(), retryBy, "User sync retry successful", true);

            return mapToUserResponse(user);

        } catch (Exception e) {
            log.error("Failed to retry sync for user {}: {}", user.getUserId(), e.getMessage(), e);

            user.setUpdatedBy(retryBy);
            userRepository.save(user);

            auditService.logUserSync(tenantId, user.getUserId(), retryBy, "User sync retry failed: " + e.getMessage(), false);

            throw new SyncException("Failed to retry sync for user", e);
        }
    }

    /**
     * helper method to update user fields from request
     * note: detailed fields removed from fabric schema - only displayName and accountEnabled stored locally
     */
    private void updateUserFields(User user, UserRequest request) {
        if (request.getDisplayName() != null) user.setDisplayName(request.getDisplayName());
        if (request.getAccountEnabled() != null) user.setAccountEnabled(request.getAccountEnabled());
    }

    /**
     * helper method to build user request from entity
     */
    private UserRequest buildUserRequestFromEntity(User user) {
        UserRequest request = new UserRequest();
        request.setEmail(user.getEmail());
        request.setDisplayName(user.getDisplayName());
        request.setAccountEnabled(user.getAccountEnabled());
        return request;
    }

    /**
     * helper method to map entity to response dto
     */
    private UserResponse mapToUserResponse(User user) {
        UserResponse response = new UserResponse();
        // id should be the database primary key (userId) for API operations
        response.setId(user.getUserId().toString());
        // databaseId kept for backward compatibility
        response.setDatabaseId(user.getUserId().toString());
        response.setEmail(user.getEmail());
        response.setDisplayName(user.getDisplayName());
        response.setAccountEnabled(user.getAccountEnabled());
        return response;
    }
}

