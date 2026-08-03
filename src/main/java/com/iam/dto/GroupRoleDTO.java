package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * qcell
 * response dto for group role assignment
 * includes assignment metadata and related entity details
 * similar to RoleAssignmentDTO but for group-based assignments
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class GroupRoleDTO {

    private UUID groupRoleId;

    private UUID tenantId;

    private UUID groupId;

    private String groupName;

    private UUID roleId;

    private String roleName;

    private UUID resourceId;

    private String resourceName;

    private String scopeType;

    private Boolean isActive;

    private LocalDateTime createdAtUTC;

    private String createdBy;

    private LocalDateTime updatedAtUTC;

    private String updatedBy;
}

