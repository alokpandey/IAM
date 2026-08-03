package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * qcell
 * response dto for role
 * includes role metadata and permissions
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RoleDTO {

    /**
     * unique role identifier
     */
    @JsonProperty("roleId")
    private UUID roleId;

    /**
     * tenant identifier
     */
    @JsonProperty("tenantId")
    private UUID tenantId;

    /**
     * role name
     */
    @JsonProperty("roleName")
    private String roleName;

    /**
     * role description
     */
    @JsonProperty("description")
    private String description;

    /**
     * json array of scope types where this role can be assigned
     */
    @JsonProperty("applicableScopes")
    private String applicableScopes;

    /**
     * whether this is a system-defined role
     */
    @JsonProperty("isSystemRole")
    private Boolean isSystemRole;

    /**
     * list of permissions for this role
     */
    @JsonProperty("permissions")
    private List<RolePermissionDTO> permissions;

    /**
     * whether role is active
     */
    @JsonProperty("isActive")
    private Boolean isActive;

    /**
     * creation timestamp
     */
    @JsonProperty("createdAtUTC")
    private LocalDateTime createdAtUTC;

    /**
     * created by user
     */
    @JsonProperty("createdBy")
    private String createdBy;

    /**
     * last update timestamp
     */
    @JsonProperty("updatedAtUTC")
    private LocalDateTime updatedAtUTC;

    /**
     * last updated by user
     */
    @JsonProperty("updatedBy")
    private String updatedBy;
}

