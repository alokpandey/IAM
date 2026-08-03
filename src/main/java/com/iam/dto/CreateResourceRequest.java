package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * qcell
 * request dto for creating a resource in the hierarchy
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateResourceRequest {

    /**
     * parent resource id (null for root level resources)
     */
    @JsonProperty("parentResourceId")
    private UUID parentResourceId;

    /**
     * resource type: ORGANIZATION, COUNTRY, REGION, SITE, DEVICE
     */
    @NotBlank(message = "resource type is required")
    @Pattern(regexp = "ORGANIZATION|COUNTRY|REGION|SITE|DEVICE", message = "resource type must be one of: ORGANIZATION, COUNTRY, REGION, SITE, DEVICE")
    @JsonProperty("resourceType")
    private String resourceType;

    /**
     * unique resource name within parent scope
     */
    @NotBlank(message = "resource name is required")
    @Size(max = 255, message = "resource name must not exceed 255 characters")
    @JsonProperty("resourceName")
    private String resourceName;

    /**
     * optional resource description
     */
    @Size(max = 1000, message = "description must not exceed 1000 characters")
    @JsonProperty("description")
    private String description;
}

