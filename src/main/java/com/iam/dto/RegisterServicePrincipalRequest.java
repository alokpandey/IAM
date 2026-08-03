package com.iam.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * qcell
 * dto for registering a service principal in iam
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegisterServicePrincipalRequest {
    
    @NotBlank(message = "Client ID is required")
    private String clientId;
    
    @NotBlank(message = "Display name is required")
    private String displayName;
    
    private String description;
    
    @NotBlank(message = "Principal type is required")
    private String principalType; // "service" or "ai_agent"

    private String scope; // "customer" or "system" - defaults to "customer"

    private String objectId;

    private List<String> roles;

    private String secretExpiresAt; // ISO-8601 date string (e.g., "2028-02-17" or "2028-02-17T00:00:00")

    private String tenantId; // optional - required for customer scope, not allowed for system scope
}

