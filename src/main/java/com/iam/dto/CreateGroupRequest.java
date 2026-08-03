package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * qcell
 * request dto for creating a new group
 * used for group-based access control
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateGroupRequest {

    /**
     * group name - must be unique within tenant
     * user-friendly name for the group
     */
    @NotBlank(message = "group name is required")
    @Size(min = 1, max = 255, message = "group name must be between 1 and 255 characters")
    @JsonProperty("groupName")
    private String groupName;

    /**
     * optional description of the group's purpose
     */
    @Size(max = 1000, message = "description must not exceed 1000 characters")
    @JsonProperty("description")
    private String description;
}

