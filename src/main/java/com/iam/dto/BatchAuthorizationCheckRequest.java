package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/**
 * qcell
 * request dto for batch authorization check
 * allows checking multiple resource-action pairs in a single request
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchAuthorizationCheckRequest {

    /**
     * user id to check authorization for
     */
    @NotNull(message = "userId is required")
    @JsonProperty("userId")
    private UUID userId;

    /**
     * list of resource-action pairs to check
     */
    @NotEmpty(message = "checks list cannot be empty")
    @Valid
    @JsonProperty("checks")
    private List<ResourceActionPair> checks;

    /**
     * nested class for resource-action pair
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResourceActionPair {

        /**
         * resource id to check access to
         */
        @NotNull(message = "resourceId is required")
        @JsonProperty("resourceId")
        private UUID resourceId;

        /**
         * action/permission to check (e.g., "device.read", "site.write")
         */
        @NotNull(message = "action is required")
        @JsonProperty("action")
        private String action;
    }
}

