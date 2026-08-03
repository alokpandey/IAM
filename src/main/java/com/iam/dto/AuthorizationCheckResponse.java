package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * qcell
 * response dto for single authorization check
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthorizationCheckResponse {

    /**
     * user id that was checked
     */
    @JsonProperty("userId")
    private UUID userId;

    /**
     * resource id that was checked
     */
    @JsonProperty("resourceId")
    private UUID resourceId;

    /**
     * action that was checked
     */
    @JsonProperty("action")
    private String action;

    /**
     * whether the action is allowed
     */
    @JsonProperty("allowed")
    private Boolean allowed;

    /**
     * reason for the decision (for debugging/auditing)
     */
    @JsonProperty("reason")
    private String reason;
}

