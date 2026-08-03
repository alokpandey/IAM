/**
 * qcell
 * global exception handler for security errors
 */
package com.qcell.iam.security.config;

import com.qcell.iam.common.dto.ErrorResponse;
import com.qcell.iam.security.filter.CorrelationIdFilter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;

/**
 * handles security-related exceptions and returns standard error responses.
 * 
 * @since 1.0.0
 */
@Slf4j
@RestControllerAdvice
public class SecurityExceptionHandler {

    /**
     * handles access denied exceptions (403 forbidden).
     * 
     * @param ex access denied exception
     * @param request web request
     * @return error response
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(
            AccessDeniedException ex,
            WebRequest request) {
        
        log.warn("access denied: {}", ex.getMessage());
        
        ErrorResponse error = ErrorResponse.of(
            HttpStatus.FORBIDDEN.value(),
            "ACCESS_DENIED",
            "access denied",
            ex.getMessage(),
            request.getDescription(false).replace("uri=", ""),
            CorrelationIdFilter.getCorrelationId()
        );
        
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(error);
    }

    /**
     * handles authentication exceptions (401 unauthorized).
     * 
     * @param ex authentication exception
     * @param request web request
     * @return error response
     */
    @ExceptionHandler({
        AuthenticationException.class,
        InsufficientAuthenticationException.class
    })
    public ResponseEntity<ErrorResponse> handleAuthenticationException(
            AuthenticationException ex,
            WebRequest request) {
        
        log.warn("authentication failed: {}", ex.getMessage());
        
        ErrorResponse error = ErrorResponse.of(
            HttpStatus.UNAUTHORIZED.value(),
            "AUTHENTICATION_FAILED",
            "authentication failed",
            ex.getMessage(),
            request.getDescription(false).replace("uri=", ""),
            CorrelationIdFilter.getCorrelationId()
        );
        
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error);
    }

    /**
     * handles invalid bearer token exceptions (401 unauthorized).
     * 
     * @param ex invalid bearer token exception
     * @param request web request
     * @return error response
     */
    @ExceptionHandler(InvalidBearerTokenException.class)
    public ResponseEntity<ErrorResponse> handleInvalidBearerToken(
            InvalidBearerTokenException ex,
            WebRequest request) {
        
        log.warn("invalid bearer token: {}", ex.getMessage());
        
        ErrorResponse error = ErrorResponse.of(
            HttpStatus.UNAUTHORIZED.value(),
            "INVALID_TOKEN",
            "invalid or expired token",
            ex.getMessage(),
            request.getDescription(false).replace("uri=", ""),
            CorrelationIdFilter.getCorrelationId()
        );
        
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error);
    }

    /**
     * handles oauth2 authentication exceptions (401 unauthorized).
     * 
     * @param ex oauth2 authentication exception
     * @param request web request
     * @return error response
     */
    @ExceptionHandler(OAuth2AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleOAuth2AuthenticationException(
            OAuth2AuthenticationException ex,
            WebRequest request) {
        
        log.warn("oauth2 authentication failed: {}", ex.getMessage());
        
        ErrorResponse error = ErrorResponse.of(
            HttpStatus.UNAUTHORIZED.value(),
            "OAUTH2_AUTHENTICATION_FAILED",
            "oauth2 authentication failed",
            ex.getMessage(),
            request.getDescription(false).replace("uri=", ""),
            CorrelationIdFilter.getCorrelationId()
        );
        
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error);
    }
}

