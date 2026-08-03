/**
 * qcell
 * token validation response dto
 */
package com.qcell.iam.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * response object for token validation requests.
 * contains validation result and enriched user/service principal info.
 * 
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TokenValidationResponse {

    /**
     * whether the token is valid.
     */
    @JsonProperty("valid")
    private Boolean valid;

    /**
     * type of token: "User" or "ServicePrincipal".
     */
    @JsonProperty("tokenType")
    private String tokenType;

    /**
     * enriched user information (for user tokens).
     */
    @JsonProperty("user")
    private UserInfo user;

    /**
     * service principal information (for service principal tokens).
     */
    @JsonProperty("servicePrincipal")
    private ServicePrincipalInfo servicePrincipal;

    /**
     * error message if validation failed.
     */
    @JsonProperty("error")
    private String error;

    /**
     * enriched user information.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class UserInfo {

        /**
         * azure ad object id.
         */
        @JsonProperty("id")
        private String id;

        /**
         * database user id (internal identifier for api operations).
         */
        @JsonProperty("databaseId")
        private String databaseId;

        /**
         * user email address.
         */
        @JsonProperty("email")
        private String email;

        /**
         * user display name.
         */
        @JsonProperty("displayName")
        private String displayName;

        /**
         * customer tenant id for multi-tenant isolation (uuid format).
         */
        @JsonProperty("customerId")
        private String customerId;

        /**
         * user roles.
         */
        @JsonProperty("roles")
        private List<String> roles;

        /**
         * user permissions.
         */
        @JsonProperty("permissions")
        private List<String> permissions;

        /**
         * customer subscription tier.
         */
        @JsonProperty("subscriptionTier")
        private String subscriptionTier;

        /**
         * whether account is enabled.
         */
        @JsonProperty("accountEnabled")
        private Boolean accountEnabled;
    }

    /**
     * service principal information.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ServicePrincipalInfo {
        
        /**
         * azure ad object id.
         */
        @JsonProperty("id")
        private String id;

        /**
         * service principal client id.
         */
        @JsonProperty("clientId")
        private String clientId;

        /**
         * service principal display name.
         */
        @JsonProperty("displayName")
        private String displayName;

        /**
         * app roles assigned to service principal.
         */
        @JsonProperty("roles")
        private List<String> roles;
    }
}

