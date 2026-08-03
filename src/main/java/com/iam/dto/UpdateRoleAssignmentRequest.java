package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * qcell
 * request dto for updating scope assignment
 * all fields are optional - only provided fields will be updated
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRoleAssignmentRequest {

    /**
     * updated expiration date/time
     * set to null to remove expiration
     */
    @JsonProperty("expiresAt")
    private LocalDateTime expiresAt;

    /**
     * whether assignment is active
     */
    @JsonProperty("isActive")
    private Boolean isActive;
}

