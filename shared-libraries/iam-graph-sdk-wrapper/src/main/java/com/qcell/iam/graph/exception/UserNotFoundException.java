/**
 * qcell
 * exception thrown when user is not found in azure ad
 */
package com.qcell.iam.graph.exception;

/**
 * thrown when attempting to retrieve or update a user that does not exist in azure ad.
 * 
 * @since 1.0.0
 */
public class UserNotFoundException extends GraphApiException {

    private final String userId;

    /**
     * creates user not found exception.
     * 
     * @param userId the user id that was not found
     */
    public UserNotFoundException(String userId) {
        super(String.format("user not found: %s", userId), "USER_NOT_FOUND", 404, null);
        this.userId = userId;
    }

    /**
     * creates user not found exception with cause.
     * 
     * @param userId the user id that was not found
     * @param cause underlying exception
     */
    public UserNotFoundException(String userId, Throwable cause) {
        super(String.format("user not found: %s", userId), "USER_NOT_FOUND", 404, cause);
        this.userId = userId;
    }

    /**
     * gets the user id that was not found.
     * 
     * @return user id
     */
    public String getUserId() {
        return userId;
    }
}

