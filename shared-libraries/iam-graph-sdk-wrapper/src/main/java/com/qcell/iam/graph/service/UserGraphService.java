/**
 * qcell
 * service for managing users in azure ad via microsoft graph api
 */
package com.qcell.iam.graph.service;

import com.microsoft.graph.models.PasswordProfile;
import com.microsoft.graph.models.User;
import com.microsoft.graph.serviceclient.GraphServiceClient;
import com.microsoft.kiota.ApiException;
import com.qcell.iam.common.dto.UserRequest;
import com.qcell.iam.common.dto.UserResponse;
import com.qcell.iam.graph.exception.GraphApiException;
import com.qcell.iam.graph.exception.UserAlreadyExistsException;
import com.qcell.iam.graph.exception.UserNotFoundException;
import com.qcell.iam.graph.mapper.ExtensionAttributeMapper;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * manages user lifecycle operations in azure ad.
 * provides create, read, update, delete operations with extension attribute support.
 * includes retry and circuit breaker for resilience.
 * 
 * @since 1.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserGraphService {

    private final GraphServiceClient graphClient;
    private final ExtensionAttributeMapper extensionMapper;
    private final Retry graphRetry;
    private final CircuitBreaker graphCircuitBreaker;

    /**
     * creates a new user in azure ad.
     *
     * @param request user creation request
     * @return created user response
     * @throws UserAlreadyExistsException if user with email already exists
     * @throws GraphApiException if graph api call fails
     */
    public UserResponse createUser(UserRequest request) {
        log.info("creating user in azure ad: {}", request.getEmail());

        try {
            // build user object
            User user = new User();
            user.setDisplayName(request.getDisplayName());
            user.setUserPrincipalName(request.getEmail());
            user.setMailNickname(extractMailNickname(request.getEmail()));
            user.setAccountEnabled(request.getAccountEnabled());

            // set password (auto-generate since not in DTO)
            PasswordProfile passwordProfile = new PasswordProfile();
            String password = generateSecurePassword();
            log.info("Auto-generated secure password for user: {}", request.getEmail());
            passwordProfile.setPassword(password);
            passwordProfile.setForceChangePasswordNextSignIn(true); // force change on first login
            user.setPasswordProfile(passwordProfile);

            // note: extension attributes removed from DTO - no longer setting additional data

            // create user with retry and circuit breaker
            User createdUser = Retry.decorateSupplier(graphRetry,
                    () -> CircuitBreaker.decorateSupplier(graphCircuitBreaker,
                            () -> executeCreateUser(user)).get()).get();

            log.info("user created successfully in azure ad: {}", createdUser.getId());
            return mapToUserResponse(createdUser);

        } catch (Exception e) {
            // check for conflict (user already exists)
            if (e.getMessage() != null && e.getMessage().contains("409")) {
                throw new UserAlreadyExistsException(request.getEmail(), e);
            }
            throw new GraphApiException("failed to create user: " + e.getMessage(), e);
        }
    }

    /**
     * creates a new user in azure ad with tenant id extension attribute.
     *
     * @param request user creation request
     * @param tenantId tenant id to set as extension attribute
     * @return created user response
     * @throws UserAlreadyExistsException if user with email already exists
     * @throws GraphApiException if graph api call fails
     */
    public UserResponse createUser(UserRequest request, String tenantId) {
        log.info("creating user in azure ad with tenantId: {} for email: {}", tenantId, request.getEmail());

        try {
            // build user object
            User user = new User();
            user.setDisplayName(request.getDisplayName());
            user.setUserPrincipalName(request.getEmail());
            user.setMailNickname(extractMailNickname(request.getEmail()));
            user.setAccountEnabled(request.getAccountEnabled());

            // set password (auto-generate since not in DTO)
            PasswordProfile passwordProfile = new PasswordProfile();
            String password = generateSecurePassword();
            log.info("Auto-generated secure password for user: {}", request.getEmail());
            passwordProfile.setPassword(password);
            passwordProfile.setForceChangePasswordNextSignIn(true); // force change on first login
            user.setPasswordProfile(passwordProfile);

            // set extension attribute for tenantId (stored as customerId in azure ad for backwards compatibility)
            if (tenantId != null && !tenantId.isEmpty()) {
                Map<String, Object> additionalData = new HashMap<>();
                additionalData.put("extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId", tenantId);
                user.setAdditionalData(additionalData);
                log.info("Setting extension attribute tenantId={} for user {}", tenantId, request.getEmail());
            }

            // create user with retry and circuit breaker
            User createdUser = Retry.decorateSupplier(graphRetry,
                    () -> CircuitBreaker.decorateSupplier(graphCircuitBreaker,
                            () -> executeCreateUser(user)).get()).get();

            log.info("user created successfully in azure ad with extension attributes: {}", createdUser.getId());
            return mapToUserResponse(createdUser);

        } catch (Exception e) {
            // check for conflict (user already exists)
            if (e.getMessage() != null && e.getMessage().contains("409")) {
                throw new UserAlreadyExistsException(request.getEmail(), e);
            }
            throw new GraphApiException("failed to create user: " + e.getMessage(), e);
        }
    }

    /**
     * retrieves a user from azure ad by user id.
     * 
     * @param userId azure ad user id
     * @return user response
     * @throws UserNotFoundException if user not found
     * @throws GraphApiException if graph api call fails
     */
    public UserResponse getUserById(String userId) {
        log.info("retrieving user from azure ad: {}", userId);

        try {
            User user = Retry.decorateSupplier(graphRetry,
                    () -> CircuitBreaker.decorateSupplier(graphCircuitBreaker,
                            () -> executeGetUser(userId)).get()).get();

            if (user == null) {
                throw new UserNotFoundException(userId);
            }

            log.info("user retrieved successfully from azure ad: {}", userId);
            return mapToUserResponse(user);

        } catch (Exception e) {
            // check for not found
            if (e.getMessage() != null && e.getMessage().contains("404")) {
                throw new UserNotFoundException(userId, e);
            }
            throw new GraphApiException("failed to retrieve user: " + e.getMessage(), e);
        }
    }

    /**
     * updates an existing user in azure ad.
     * 
     * @param userId azure ad user id
     * @param request user update request
     * @return updated user response
     * @throws UserNotFoundException if user not found
     * @throws GraphApiException if graph api call fails
     */
    public UserResponse updateUser(String userId, UserRequest request) {
        log.info("updating user in azure ad: {}", userId);

        try {
            // build user update object
            User user = new User();
            
            if (request.getDisplayName() != null) {
                user.setDisplayName(request.getDisplayName());
            }
            
            if (request.getAccountEnabled() != null) {
                user.setAccountEnabled(request.getAccountEnabled());
            }

            // note: password and extension attributes removed from DTO

            // update user with retry and circuit breaker
            Retry.decorateRunnable(graphRetry,
                    () -> CircuitBreaker.decorateRunnable(graphCircuitBreaker,
                            () -> executeUpdateUser(userId, user)).run()).run();

            log.info("user updated successfully in azure ad: {}", userId);
            
            // retrieve updated user
            return getUserById(userId);

        } catch (Exception e) {
            // check for not found
            if (e.getMessage() != null && e.getMessage().contains("404")) {
                throw new UserNotFoundException(userId, e);
            }
            throw new GraphApiException("failed to update user: " + e.getMessage(), e);
        }
    }

    /**
     * deletes a user from azure ad (permanently).
     * first performs soft delete, then permanently deletes from recycle bin.
     * this allows testing/demo scenarios where users need to be recreated immediately.
     *
     * @param userId azure ad user id
     * @throws UserNotFoundException if user not found
     * @throws GraphApiException if graph api call fails
     */
    public void deleteUser(String userId) {
        log.info("deleting user from azure ad (permanent): {}", userId);

        try {
            // step 1: soft delete the user (moves to recycle bin)
            Retry.decorateRunnable(graphRetry,
                    () -> CircuitBreaker.decorateRunnable(graphCircuitBreaker,
                            () -> executeDeleteUser(userId)).run()).run();

            log.info("user soft-deleted from azure ad: {}", userId);
        } catch (Exception e) {
            // check for not found during soft delete
            if (isNotFoundException(e)) {
                log.warn("user {} not found in azure ad, may already be deleted", userId);
                throw new UserNotFoundException(userId, e);
            }
            throw new GraphApiException("failed to delete user: " + e.getMessage(), e);
        }

        try {
            // step 2: permanently delete from recycle bin
            // this allows the same userPrincipalName to be reused immediately
            Retry.decorateRunnable(graphRetry,
                    () -> CircuitBreaker.decorateRunnable(graphCircuitBreaker,
                            () -> executePermanentDeleteUser(userId)).run()).run();

            log.info("user permanently deleted from azure ad: {}", userId);
        } catch (Exception e) {
            if (isNotFoundException(e)) {
                log.warn("recycle bin purge returned 404 for user {} - already purged or not yet visible, treating as success",
                        userId);
                return;
            }
            throw new GraphApiException("failed to permanently delete user: " + e.getMessage(), e);
        }
    }

    private boolean isNotFoundException(Throwable throwable) {
        while (throwable != null) {
            if (throwable instanceof ApiException apiException
                    && apiException.getResponseStatusCode() == 404) {
                return true;
            }
            throwable = throwable.getCause();
        }
        return false;
    }

    // private helper methods for graph api calls

    private User executeCreateUser(User user) {
        log.info("Executing Graph API POST /users - displayName: {}, upn: {}",
                user.getDisplayName(), user.getUserPrincipalName());
        log.debug("Graph API request details - accountEnabled: {}, mailNickname: {}",
                user.getAccountEnabled(), user.getMailNickname());

        try {
            User createdUser = graphClient.users().post(user);
            log.info("Graph API POST /users completed successfully - userId: {}", createdUser.getId());
            return createdUser;
        } catch (Exception e) {
            log.error("Graph API POST /users failed - error: {}", e.getMessage(), e);
            throw e;
        }
    }

    private User executeGetUser(String userId) {
        // use $select to explicitly request extension attributes
        // extension attributes must be explicitly requested in $select
        return graphClient.users().byUserId(userId).get(requestConfig -> {
            requestConfig.queryParameters.select = new String[]{
                "id", "displayName", "mail", "userPrincipalName", "givenName", "surname",
                "accountEnabled", "jobTitle", "department", "officeLocation",
                "mobilePhone", "businessPhones", "createdDateTime",
                "extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId"
            };
        });
    }

    private void executeUpdateUser(String userId, User user) {
        graphClient.users().byUserId(userId).patch(user);
    }

    private void executeDeleteUser(String userId) {
        graphClient.users().byUserId(userId).delete();
    }

    private void executePermanentDeleteUser(String userId) {
        // permanently delete user from recycle bin (deletedItems)
        // DELETE /directory/deletedItems/{id}
        graphClient.directory().deletedItems().byDirectoryObjectId(userId).delete();
    }

    private UserResponse mapToUserResponse(User user) {
        UserResponse response = new UserResponse();
        response.setId(user.getId());
        response.setEmail(user.getMail());
        response.setUserPrincipalName(user.getUserPrincipalName());
        response.setDisplayName(user.getDisplayName());
        response.setGivenName(user.getGivenName());
        response.setSurname(user.getSurname());
        response.setAccountEnabled(user.getAccountEnabled());
        response.setJobTitle(user.getJobTitle());
        response.setDepartment(user.getDepartment());
        response.setOfficeLocation(user.getOfficeLocation());
        response.setMobilePhone(user.getMobilePhone());

        // map business phones (take first one if available)
        if (user.getBusinessPhones() != null && !user.getBusinessPhones().isEmpty()) {
            response.setBusinessPhone(user.getBusinessPhones().get(0));
        }

        response.setCreatedDateTime(user.getCreatedDateTime());

        // map extension attributes
        if (user.getAdditionalData() != null) {
            extensionMapper.fromExtensionAttributes(user.getAdditionalData(), response);
        }

        return response;
    }

    private String extractMailNickname(String email) {
        // extract part before @ as mail nickname
        int atIndex = email.indexOf('@');
        return atIndex > 0 ? email.substring(0, atIndex) : email;
    }

    /**
     * generates a secure random password that meets azure ad password policy requirements.
     * password will contain:
     * - at least 16 characters
     * - uppercase letters
     * - lowercase letters
     * - digits
     * - special characters
     *
     * @return secure random password
     */
    private String generateSecurePassword() {
        SecureRandom random = new SecureRandom();
        String uppercase = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        String lowercase = "abcdefghijklmnopqrstuvwxyz";
        String digits = "0123456789";
        String special = "@$!%*?&";
        String allChars = uppercase + lowercase + digits + special;

        StringBuilder password = new StringBuilder(16);

        // ensure at least one character from each category
        password.append(uppercase.charAt(random.nextInt(uppercase.length())));
        password.append(lowercase.charAt(random.nextInt(lowercase.length())));
        password.append(digits.charAt(random.nextInt(digits.length())));
        password.append(special.charAt(random.nextInt(special.length())));

        // fill remaining characters randomly
        for (int i = 4; i < 16; i++) {
            password.append(allChars.charAt(random.nextInt(allChars.length())));
        }

        // shuffle the password to avoid predictable patterns
        char[] passwordArray = password.toString().toCharArray();
        for (int i = passwordArray.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            char temp = passwordArray[i];
            passwordArray[i] = passwordArray[j];
            passwordArray[j] = temp;
        }

        return new String(passwordArray);
    }
}
