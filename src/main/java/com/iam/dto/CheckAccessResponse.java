package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * qcell
 * response dto for authorization check endpoint
 * contains authorization decision and reason
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CheckAccessResponse {

    /**
     * whether access is allowed
     */
    @JsonProperty("allowed")
    private Boolean allowed;

    /**
     * user id that was checked
     */
    @JsonProperty("userId")
    private UUID userId;

    /**
     * action that was checked
     */
    @JsonProperty("action")
    private String action;

    /**
     * resource id that was checked
     */
    @JsonProperty("resourceId")
    private UUID resourceId;

    /**
     * tenant id
     */
    @JsonProperty("tenantId")
    private UUID tenantId;

    /**
     * reason for decision (especially useful for denials)
     */
    @JsonProperty("reason")
    private String reason;

    /**
     * timestamp of the check
     */
    @JsonProperty("timestamp")
    private String timestamp;
}

