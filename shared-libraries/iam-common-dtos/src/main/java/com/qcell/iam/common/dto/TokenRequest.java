/**
 * qcell
 * service principal token request dto
 */
package com.qcell.iam.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * request object for obtaining service principal access token.
 * used by backend services to get tokens for calling other services.
 *
 * supports two authentication modes:
 * 1. client credentials - clientId and clientSecret required
 * 2. managed identity - clientId and clientSecret not needed (iam uses its own managed identity)
 *
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TokenRequest {

    /**
     * azure ad client id of the requesting service.
     * optional - only required when iam is configured to use client credentials mode.
     */
    @JsonProperty("clientId")
    private String clientId;

    /**
     * azure ad client secret of the requesting service.
     * optional - only required when iam is configured to use client credentials mode.
     */
    @JsonProperty("clientSecret")
    private String clientSecret;

    /**
     * scope for the token (e.g., api://weather-service/.default).
     */
    @NotBlank(message = "scope is required")
    @JsonProperty("scope")
    private String scope;
}

