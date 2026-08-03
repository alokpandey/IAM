package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * qcell
 * request dto for single authorization check
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthorizationCheckRequest {

    /**
     * user id to check authorization for
     */
    @NotNull(message = "userId is required")
    @JsonProperty("userId")
    private UUID userId;

    /**
     * resource id to check access to
     */
    @NotNull(message = "resourceId is required")
    @JsonProperty("resourceId")
    private UUID resourceId;

    /**
     * action/permission to check (e.g., "device.read", "site.write")
     */
    @NotBlank(message = "action is required")
    @JsonProperty("action")
    private String action;
}

