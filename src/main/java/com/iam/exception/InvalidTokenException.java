package com.iam.exception;

/**
 * qcell
 * exception thrown when a JWT token is invalid, expired, or of the wrong type
 *
 * Use this exception for authentication/token issues that should result in 401 unauthorized:
 * - User not found in database for authenticated token
 * - Tenant not found for authenticated user
 * - Wrong token type (user token vs service principal token)
 * - Token validation failures related to business logic
 *
 * The exception message will be exposed to clients, so ensure it:
 * - Does not contain sensitive information
 * - Is user-friendly and actionable
 * - Clearly describes the authentication issue
 *
 * Results in 401 unauthorized response with error code: INVALID_TOKEN
 */
public class InvalidTokenException extends RuntimeException {

    public InvalidTokenException(String message) {
        super(message);
    }

    public InvalidTokenException(String message, Throwable cause) {
        super(message, cause);
    }
}

