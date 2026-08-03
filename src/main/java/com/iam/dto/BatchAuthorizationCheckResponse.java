package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/**
 * qcell
 * response dto for batch authorization check
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchAuthorizationCheckResponse {

    /**
     * user id that was checked
     */
    @JsonProperty("userId")
    private UUID userId;

    /**
     * list of authorization results
     */
    @JsonProperty("results")
    private List<AuthorizationResult> results;

    /**
     * nested class for individual authorization result
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuthorizationResult {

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
}

