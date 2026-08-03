/**
 * qcell
 * field-level validation error dto
 */
package com.qcell.iam.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * represents a single field validation error.
 * used in error response for 400 bad request scenarios.
 * 
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidationError {

    /**
     * name of the field that failed validation.
     */
    @JsonProperty("field")
    private String field;

    /**
     * rejected value that caused the validation failure.
     */
    @JsonProperty("rejectedValue")
    private Object rejectedValue;

    /**
     * validation error message.
     */
    @JsonProperty("message")
    private String message;
}

