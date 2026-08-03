package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * qcell
 * request dto for assigning a role to a user at a specific scope
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignRoleRequest {

    /**
     * user id to assign the role to
     */
    @NotNull(message = "userId is required")
    @JsonProperty("userId")
    private UUID userId;

    /**
     * role id to assign
     */
    @NotNull(message = "roleId is required")
    @JsonProperty("roleId")
    private UUID roleId;

    /**
     * resource id defining the scope of the assignment
     */
    @NotNull(message = "resourceId is required")
    @JsonProperty("resourceId")
    private UUID resourceId;

    /**
     * optional expiration date for temporary assignments
     */
    @JsonProperty("expiresAt")
    private LocalDateTime expiresAt;
}

