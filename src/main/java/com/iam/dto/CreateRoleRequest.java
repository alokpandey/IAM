package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * qcell
 * request dto for creating a new role
 * includes role metadata and permissions
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRoleRequest {

    /**
     * role name - must be unique within tenant
     * allowed: alphanumeric, dots, hyphens
     */
    @NotBlank(message = "role name is required")
    @Pattern(regexp = "^[a-zA-Z0-9.-]+$", message = "role name must contain only alphanumeric characters, dots, and hyphens")
    @Size(min = 3, max = 100, message = "role name must be between 3 and 100 characters")
    @JsonProperty("roleName")
    private String roleName;

    /**
     * role description
     */
    @Size(max = 500, message = "description must not exceed 500 characters")
    @JsonProperty("description")
    private String description;

    /**
     * list of permissions for this role
     */
    @NotNull(message = "permissions list is required")
    @Valid
    @JsonProperty("permissions")
    private List<RolePermissionDTO> permissions;

    /**
     * json array of scope types where this role can be assigned
     * example: ["TENANT", "REGION", "SITE"]
     * optional for system roles (when tenantId is null)
     */
    @Size(max = 500, message = "applicable scopes must not exceed 500 characters")
    @JsonProperty("applicableScopes")
    private String applicableScopes;
}

