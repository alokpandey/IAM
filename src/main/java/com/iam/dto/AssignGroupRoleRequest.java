package com.iam.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * qcell
 * request dto for assigning a role to a group at a specific scope
 * supports hierarchical rbac with scope-based permissions
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignGroupRoleRequest {

    /**
     * role id to assign to the group
     */
    @NotNull(message = "roleId is required")
    private UUID roleId;

    /**
     * resource id defining the scope of the assignment
     * this is the resource hierarchy level where the group role becomes effective
     * examples: tenant id, region id, site id, device id
     */
    @NotNull(message = "resourceId is required")
    private UUID resourceId;

    /**
     * optional reason for assignment for audit trail
     */
    @Size(max = 500, message = "assignmentReason must not exceed 500 characters")
    private String assignmentReason;
}

