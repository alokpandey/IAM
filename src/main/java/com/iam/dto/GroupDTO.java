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
 * response dto for group
 * includes group metadata and audit information
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class GroupDTO {

    /**
     * unique group identifier
     */
    @JsonProperty("groupId")
    private UUID groupId;

    /**
     * tenant identifier
     */
    @JsonProperty("tenantId")
    private UUID tenantId;

    /**
     * group name
     */
    @JsonProperty("groupName")
    private String groupName;

    /**
     * group description
     */
    @JsonProperty("description")
    private String description;

    /**
     * whether group is active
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

    /**
     * optional: number of members in the group
     */
    @JsonProperty("memberCount")
    private Integer memberCount;

    /**
     * optional: number of roles assigned to the group
     */
    @JsonProperty("roleCount")
    private Integer roleCount;
}

