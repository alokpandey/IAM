package com.iam.exception;

import com.qcell.iam.common.dto.ErrorResponse;
import com.qcell.iam.common.dto.ValidationError;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.ArrayList;
import java.util.List;

/**
 * qcell
 * global exception handler for rest controllers
 * provides consistent error responses across the application
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /**
     * handle validation errors
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(
            MethodArgumentNotValidException ex,
            HttpServletRequest request) {
        log.warn("Validation error: {}", ex.getMessage());

        List<ValidationError> validationErrors = new ArrayList<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            validationErrors.add(ValidationError.builder()
                    .field(error.getField())
                    .rejectedValue(error.getRejectedValue())
                    .message(error.getDefaultMessage())
                    .build());
        }

        ErrorResponse errorResponse = ErrorResponse.validationError(
                HttpStatus.BAD_REQUEST.value(),
                "Validation failed",
                request.getRequestURI(),
                MDC.get("correlationId"),
                validationErrors
        );

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
    }

    /**
     * handle access denied errors
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException(
            AccessDeniedException ex,
            HttpServletRequest request) {
        log.warn("Access denied: {}", ex.getMessage());

        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.FORBIDDEN.value(),
                "ACCESS_DENIED",
                "You do not have permission to perform this action",
                ex.getMessage(),
                request.getRequestURI(),
                MDC.get("correlationId")
        );

        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(errorResponse);
    }

    /**
     * handle resource not found errors
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleResourceNotFoundException(
            ResourceNotFoundException ex,
            HttpServletRequest request) {
        log.warn("Resource not found: {}", ex.getMessage());

        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                "RESOURCE_NOT_FOUND",
                ex.getMessage(),
                null,
                request.getRequestURI(),
                MDC.get("correlationId")
        );

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorResponse);
    }

    /**
     * handle resource already exists errors
     */
    @ExceptionHandler(ResourceAlreadyExistsException.class)
    public ResponseEntity<ErrorResponse> handleResourceAlreadyExistsException(
            ResourceAlreadyExistsException ex,
            HttpServletRequest request) {
        log.warn("Resource already exists: {}", ex.getMessage());

        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                "RESOURCE_ALREADY_EXISTS",
                ex.getMessage(),
                null,
                request.getRequestURI(),
                MDC.get("correlationId")
        );

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
    }

    /**
     * handle sync errors
     */
    @ExceptionHandler(SyncException.class)
    public ResponseEntity<ErrorResponse> handleSyncException(
            SyncException ex,
            HttpServletRequest request) {
        log.error("Sync error: {}", ex.getMessage(), ex);

        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "SYNC_ERROR",
                ex.getMessage(),
                ex.getCause() != null ? ex.getCause().getMessage() : null,
                request.getRequestURI(),
                MDC.get("correlationId")
        );

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
    }

    /**
     * handle authentication failed errors
     */
    @ExceptionHandler(AuthenticationFailedException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationFailedException(
            AuthenticationFailedException ex,
            HttpServletRequest request) {
        log.warn("Authentication failed: {}", ex.getMessage());

        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.UNAUTHORIZED.value(),
                "AUTHENTICATION_FAILED",
                ex.getMessage(),
                null,
                request.getRequestURI(),
                MDC.get("correlationId")
        );

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(errorResponse);
    }

    /**
     * handle invalid request errors
     *
     * Use InvalidRequestException for business logic validation that should result in 400 bad request.
     *
     * Examples:
     * - Missing required parameter not covered by @Valid (e.g., "userId required for admin override")
     * - Invalid combination of parameters (e.g., "cannot specify tenantId for regular users")
     * - Business rule violation (e.g., "resource name already exists")
     *
     * DO NOT use IllegalArgumentException in controllers - use this exception instead.
     * The exception message should be safe to expose to clients (no sensitive details).
     */
    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRequestException(
            InvalidRequestException ex,
            HttpServletRequest request) {
        log.warn("Invalid request: {}", ex.getMessage());

        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                "INVALID_REQUEST",
                ex.getMessage(),
                null,
                request.getRequestURI(),
                MDC.get("correlationId")
        );

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
    }

    /**
     * handle invalid token errors (JWT validation failures, wrong token type)
     *
     * Use InvalidTokenException for authentication/token issues that should result in 401 unauthorized.
     *
     * Examples:
     * - User not found in database for authenticated token
     * - Tenant not found for authenticated user
     * - Wrong token type (e.g., user token instead of service principal token)
     *
     * The exception message should be safe to expose to clients.
     */
    @ExceptionHandler(InvalidTokenException.class)
    public ResponseEntity<ErrorResponse> handleInvalidTokenException(
            InvalidTokenException ex,
            HttpServletRequest request) {
        log.warn("Invalid token: {}", ex.getMessage());

        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.UNAUTHORIZED.value(),
                "INVALID_TOKEN",
                ex.getMessage(),
                null,
                request.getRequestURI(),
                MDC.get("correlationId")
        );

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(errorResponse);
    }

    /**
     * handle data integrity violation errors
     * typically caused by unique constraint violations
     */
    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolationException(
            org.springframework.dao.DataIntegrityViolationException ex,
            HttpServletRequest request) {
        log.warn("Data integrity violation: {}", ex.getMessage());

        // extract user-friendly message from constraint violation
        String message = "The operation violates a data constraint. This might be due to duplicate data or a related record issue.";

        // check if it's a unique constraint violation
        if (ex.getMessage() != null && ex.getMessage().contains("UNIQUE KEY constraint")) {
            message = "A record with this information already exists. Please use different values.";
        }

        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                "DATA_INTEGRITY_VIOLATION",
                message,
                null,  // don't expose technical details
                request.getRequestURI(),
                MDC.get("correlationId")
        );

        return ResponseEntity.status(HttpStatus.CONFLICT).body(errorResponse);
    }

    /**
     * handle generic runtime errors
     *
     * IMPORTANT: This is a catch-all for unexpected RuntimeExceptions (including IllegalArgumentException).
     * Controllers should NOT throw IllegalArgumentException - use InvalidRequestException instead.
     *
     * If IllegalArgumentException reaches this handler, it indicates a programming error,
     * not a user error. We intentionally return 500 to surface it in monitoring.
     *
     * The exception message is NOT exposed to clients to prevent information disclosure.
     */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ErrorResponse> handleRuntimeException(
            RuntimeException ex,
            HttpServletRequest request) {
        log.error("Unexpected runtime error: {}", ex.getMessage(), ex);

        // DO NOT expose the raw exception message - it may contain sensitive details
        String safeMessage = "An internal error occurred. Please contact support with the correlation ID.";

        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "INTERNAL_ERROR",
                safeMessage,
                null,  // details intentionally hidden from client
                request.getRequestURI(),
                MDC.get("correlationId")
        );

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
    }

    /**
     * handle all other errors
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(
            Exception ex,
            HttpServletRequest request) {
        log.error("Unexpected error: {}", ex.getMessage(), ex);

        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "UNEXPECTED_ERROR",
                "An unexpected error occurred. Please contact support.",
                ex.getMessage(),
                request.getRequestURI(),
                MDC.get("correlationId")
        );

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
    }
}

