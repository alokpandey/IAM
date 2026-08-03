package com.iam.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * qcell
 * dto for service principal response
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServicePrincipalDTO {
    private UUID servicePrincipalId;
    private UUID tenantId;
    private String clientId;
    private String displayName;
    private String description;
    private String principalType;
    private String scope; // "customer" or "system"
    private String objectId;
    private List<String> roles;
    private LocalDateTime secretExpiresAt;
    private Boolean isActive;
    private LocalDateTime createdAtUTC;
    private String createdBy;
}

