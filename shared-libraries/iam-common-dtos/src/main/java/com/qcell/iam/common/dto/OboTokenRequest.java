/**
 * qcell
 * on-behalf-of token request dto
 */
package com.qcell.iam.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * request object for on-behalf-of token exchange.
 * used by backend services to exchange user tokens for downstream service tokens
 * while preserving user identity.
 * 
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OboTokenRequest {

    /**
     * azure ad client id of the requesting service (service-1).
     */
    @NotBlank(message = "client id is required")
    @JsonProperty("clientId")
    private String clientId;

    /**
     * azure ad client secret of the requesting service (service-1).
     */
    @NotBlank(message = "client secret is required")
    @JsonProperty("clientSecret")
    private String clientSecret;

    /**
     * original user jwt token from the authorization header.
     * this token will be used as assertion for obo flow.
     */
    @NotBlank(message = "user token is required")
    @JsonProperty("userToken")
    private String userToken;

    /**
     * scope for the downstream service (service-2).
     * format: api://downstream-service-id/.default
     */
    @NotBlank(message = "scope is required")
    @JsonProperty("scope")
    private String scope;

    /**
     * optional requested token use (e.g., "on_behalf_of").
     * defaults to "on_behalf_of" if not specified.
     */
    @JsonProperty("requestedTokenUse")
    @Builder.Default
    private String requestedTokenUse = "on_behalf_of";
}

