package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * qcell
 * response dto for scope assignment
 * includes assignment metadata and related entity details
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RoleAssignmentDTO {

    @JsonProperty("scopeAssignmentId")
    private UUID scopeAssignmentId;

    @JsonProperty("tenantId")
    private UUID tenantId;

    @JsonProperty("userId")
    private UUID userId;

    @JsonProperty("roleId")
    private UUID roleId;

    @JsonProperty("roleName")
    private String roleName;

    @JsonProperty("resourceId")
    private UUID resourceId;

    @JsonProperty("resourceName")
    private String resourceName;

    @JsonProperty("scopeType")
    private String scopeType;

    @JsonProperty("assignedBy")
    private String assignedBy;

    @JsonProperty("assignedAt")
    private LocalDateTime assignedAt;

    @JsonProperty("expiresAt")
    private LocalDateTime expiresAt;

    @JsonProperty("isActive")
    private Boolean isActive;

    @JsonProperty("createdAtUTC")
    private LocalDateTime createdAtUTC;

    @JsonProperty("createdBy")
    private String createdBy;
}

