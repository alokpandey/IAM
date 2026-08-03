package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * qcell
 * request dto for updating an existing group
 * allows updating group name and description
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateGroupRequest {

    /**
     * updated group name (optional)
     * if provided, must be unique within tenant
     */
    @Size(min = 1, max = 255, message = "group name must be between 1 and 255 characters")
    @JsonProperty("groupName")
    private String groupName;

    /**
     * updated description (optional)
     */
    @Size(max = 1000, message = "description must not exceed 1000 characters")
    @JsonProperty("description")
    private String description;

    /**
     * updated active status (optional)
     */
    @JsonProperty("isActive")
    private Boolean isActive;
}

