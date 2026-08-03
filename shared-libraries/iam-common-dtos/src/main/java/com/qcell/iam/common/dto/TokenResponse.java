/**
 * qcell
 * service principal token response dto
 */
package com.qcell.iam.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * response object containing service principal access token.
 * returned when backend service requests token from iam service.
 * 
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TokenResponse {

    /**
     * jwt access token.
     */
    @JsonProperty("access_token")
    private String accessToken;

    /**
     * token type (always "Bearer").
     */
    @JsonProperty("token_type")
    @Builder.Default
    private String tokenType = "Bearer";

    /**
     * token expiration time in seconds.
     */
    @JsonProperty("expires_in")
    private Integer expiresIn;

    /**
     * scope granted for this token.
     */
    @JsonProperty("scope")
    private String scope;
}

