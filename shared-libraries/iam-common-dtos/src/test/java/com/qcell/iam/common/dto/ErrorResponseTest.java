/**
 * qcell
 * unit tests for error response dto
 */
package com.qcell.iam.common.dto;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * tests error response dto factory methods and structure.
 * 
 * @since 1.0.0
 */
class ErrorResponseTest {

    @Test
    void testValidationErrorFactory() {
        // given
        List<ValidationError> validationErrors = Arrays.asList(
                ValidationError.builder()
                        .field("email")
                        .rejectedValue("invalid")
                        .message("email must be valid")
                        .build(),
                ValidationError.builder()
                        .field("password")
                        .rejectedValue("short")
                        .message("password must be between 8 and 256 characters")
                        .build()
        );

        // when
        ErrorResponse response = ErrorResponse.validationError(
                400,
                "validation failed",
                "/api/users",
                "corr-123",
                validationErrors
        );

        // then
        assertEquals(400, response.getStatus());
        assertEquals("VALIDATION_FAILED", response.getErrorCode());
        assertEquals("validation failed", response.getMessage());
        assertEquals("/api/users", response.getPath());
        assertEquals("corr-123", response.getCorrelationId());
        assertEquals(2, response.getValidationErrors().size());
        assertNotNull(response.getTimestamp());
    }

    @Test
    void testGeneralErrorFactory() {
        // given/when
        ErrorResponse response = ErrorResponse.of(
                401,
                "INVALID_CREDENTIALS",
                "authentication failed",
                "client credentials are invalid",
                "/api/auth/token",
                "corr-456"
        );

        // then
        assertEquals(401, response.getStatus());
        assertEquals("INVALID_CREDENTIALS", response.getErrorCode());
        assertEquals("authentication failed", response.getMessage());
        assertEquals("client credentials are invalid", response.getDetails());
        assertEquals("/api/auth/token", response.getPath());
        assertEquals("corr-456", response.getCorrelationId());
        assertNotNull(response.getTimestamp());
        assertNull(response.getValidationErrors());
    }

    @Test
    void testBuilder() {
        // given/when
        ErrorResponse response = ErrorResponse.builder()
                .status(500)
                .errorCode("INTERNAL_ERROR")
                .message("internal server error")
                .path("/api/users")
                .correlationId("corr-789")
                .build();

        // then
        assertEquals(500, response.getStatus());
        assertEquals("INTERNAL_ERROR", response.getErrorCode());
        assertEquals("internal server error", response.getMessage());
        assertEquals("/api/users", response.getPath());
        assertEquals("corr-789", response.getCorrelationId());
        assertNotNull(response.getTimestamp());
    }
}

