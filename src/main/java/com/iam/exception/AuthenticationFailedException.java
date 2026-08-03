package com.iam.exception;

/**
 * qcell
 * exception thrown when authentication fails due to invalid credentials
 */
public class AuthenticationFailedException extends RuntimeException {
    
    public AuthenticationFailedException(String message) {
        super(message);
    }
    
    public AuthenticationFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}

