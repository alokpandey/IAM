/**
 * qcell
 * exception thrown when attempting to create a user that already exists
 */
package com.qcell.iam.graph.exception;

/**
 * thrown when attempting to create a user with an email that already exists in azure ad.
 * 
 * @since 1.0.0
 */
public class UserAlreadyExistsException extends GraphApiException {

    private final String email;

    /**
     * creates user already exists exception.
     * 
     * @param email the email that already exists
     */
    public UserAlreadyExistsException(String email) {
        super(String.format("user already exists with email: %s", email), "USER_ALREADY_EXISTS", 409, null);
        this.email = email;
    }

    /**
     * creates user already exists exception with cause.
     * 
     * @param email the email that already exists
     * @param cause underlying exception
     */
    public UserAlreadyExistsException(String email, Throwable cause) {
        super(String.format("user already exists with email: %s", email), "USER_ALREADY_EXISTS", 409, cause);
        this.email = email;
    }

    /**
     * gets the email that already exists.
     * 
     * @return email address
     */
    public String getEmail() {
        return email;
    }
}

