package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * qcell
 * dto for role permission
 * represents individual permission assigned to a role
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RolePermissionDTO {

    /**
     * permission action in format: resource.action or domain.resource.action
     * examples: device.read, site.write, iam.role.create, iam.user.update
     */
    @NotBlank(message = "permission action is required")
    @Pattern(regexp = "^[a-z]+\\.[a-z]+(?:\\.[a-z]+)?$", message = "permission action must be in format: resource.action or domain.resource.action (lowercase)")
    @Size(max = 100, message = "permission action must not exceed 100 characters")
    @JsonProperty("permissionAction")
    private String permissionAction;

    /**
     * optional resource type to scope permission
     * examples: DEVICE, SITE, REGION
     */
    @Pattern(regexp = "^[A-Z_]+$", message = "resource type must be uppercase with underscores")
    @Size(max = 50, message = "resource type must not exceed 50 characters")
    @JsonProperty("resourceType")
    private String resourceType;

    /**
     * optional json conditions for abac support
     * example: {"deviceType": "solar-panel"}
     */
    @Size(max = 1000, message = "conditions must not exceed 1000 characters")
    @JsonProperty("conditions")
    private String conditions;
}

