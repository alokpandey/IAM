package com.iam.exception;

/**
 * qcell
 * exception thrown when a request contains invalid parameters or malformed data
 *
 * Use this exception instead of IllegalArgumentException in controllers for:
 * - Missing required parameters not covered by @Valid annotation
 * - Invalid combinations of parameters
 * - Business rule violations that result in 400 bad request
 *
 * The exception message will be exposed to clients, so ensure it:
 * - Does not contain sensitive information
 * - Is user-friendly and actionable
 * - Clearly describes what is wrong
 *
 * Results in 400 bad request response with error code: INVALID_REQUEST
 */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }

    public InvalidRequestException(String message, Throwable cause) {
        super(message, cause);
    }
}

