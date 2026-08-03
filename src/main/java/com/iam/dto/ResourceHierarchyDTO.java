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
 * response dto for resource hierarchy
 * includes resource metadata and optional children for tree representation
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ResourceHierarchyDTO {

    @JsonProperty("resourceId")
    private UUID resourceId;

    @JsonProperty("tenantId")
    private UUID tenantId;

    @JsonProperty("parentResourceId")
    private UUID parentResourceId;

    @JsonProperty("resourceType")
    private String resourceType;

    @JsonProperty("resourceName")
    private String resourceName;

    @JsonProperty("description")
    private String description;

    @JsonProperty("isActive")
    private Boolean isActive;

    @JsonProperty("createdAtUTC")
    private LocalDateTime createdAtUTC;

    @JsonProperty("createdBy")
    private String createdBy;

    @JsonProperty("updatedAtUTC")
    private LocalDateTime updatedAtUTC;

    @JsonProperty("updatedBy")
    private String updatedBy;

    /**
     * optional children for tree representation
     */
    @JsonProperty("children")
    private List<ResourceHierarchyDTO> children;
}

