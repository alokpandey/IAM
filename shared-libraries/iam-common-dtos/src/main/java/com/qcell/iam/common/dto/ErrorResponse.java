/**
 * qcell
 * standard error response dto
 */
package com.qcell.iam.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * standard error response format for all api errors.
 * provides consistent error structure across all microservices.
 * 
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {

    /**
     * http status code.
     */
    @JsonProperty("status")
    private Integer status;

    /**
     * error code for client-side handling.
     * examples: INVALID_CREDENTIALS, USER_ALREADY_EXISTS, VALIDATION_FAILED
     */
    @JsonProperty("errorCode")
    private String errorCode;

    /**
     * human-readable error message.
     */
    @JsonProperty("message")
    private String message;

    /**
     * detailed error description for debugging.
     */
    @JsonProperty("details")
    private String details;

    /**
     * api path where the error occurred.
     */
    @JsonProperty("path")
    private String path;

    /**
     * timestamp when the error occurred.
     */
    @JsonProperty("timestamp")
    @Builder.Default
    private OffsetDateTime timestamp = OffsetDateTime.now();

    /**
     * correlation id for distributed tracing.
     */
    @JsonProperty("correlationId")
    private String correlationId;

    /**
     * field-level validation errors (for 400 bad request).
     */
    @JsonProperty("validationErrors")
    private List<ValidationError> validationErrors;

    /**
     * creates error response for validation failures.
     * 
     * @param status http status code
     * @param message error message
     * @param path request path
     * @param correlationId correlation id
     * @param validationErrors list of field validation errors
     * @return error response object
     */
    public static ErrorResponse validationError(
            Integer status,
            String message,
            String path,
            String correlationId,
            List<ValidationError> validationErrors) {
        return ErrorResponse.builder()
                .status(status)
                .errorCode("VALIDATION_FAILED")
                .message(message)
                .path(path)
                .correlationId(correlationId)
                .validationErrors(validationErrors)
                .build();
    }

    /**
     * creates error response for general errors.
     * 
     * @param status http status code
     * @param errorCode error code
     * @param message error message
     * @param details error details
     * @param path request path
     * @param correlationId correlation id
     * @return error response object
     */
    public static ErrorResponse of(
            Integer status,
            String errorCode,
            String message,
            String details,
            String path,
            String correlationId) {
        return ErrorResponse.builder()
                .status(status)
                .errorCode(errorCode)
                .message(message)
                .details(details)
                .path(path)
                .correlationId(correlationId)
                .build();
    }
}

