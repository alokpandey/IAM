package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * qcell
 * request dto for updating resource hierarchy
 * all fields are optional - only provided fields will be updated
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateResourceRequest {

    /**
     * updated resource name
     */
    @Size(max = 255, message = "resource name must not exceed 255 characters")
    @JsonProperty("resourceName")
    private String resourceName;

    /**
     * updated description
     */
    @Size(max = 1000, message = "description must not exceed 1000 characters")
    @JsonProperty("description")
    private String description;

    /**
     * updated metadata as json string
     */
    @JsonProperty("metadata")
    private String metadata;

    /**
     * whether resource is active
     */
    @JsonProperty("isActive")
    private Boolean isActive;
}

