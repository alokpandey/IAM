/**
 * qcell
 * user creation and update request dto
 * aligned with fabric database schema - only fields stored in security.Users table
 */
package com.qcell.iam.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * request object for user creation and update operations.
 * contains only fields stored in fabric database security.Users table.
 * detailed user information is managed by azure ad and fetched via graph api when needed.
 *
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserRequest {

    /**
     * user's email address, used as username in azure ad.
     * must be unique across the tenant.
     */
    @NotBlank(message = "email is required")
    @Email(message = "email must be valid")
    @JsonProperty("email")
    private String email;

    /**
     * user's display name shown in applications.
     */
    @NotBlank(message = "display name is required")
    @Size(min = 1, max = 256, message = "display name must be between 1 and 256 characters")
    @JsonProperty("displayName")
    private String displayName;

    /**
     * whether the user account is enabled.
     * defaults to true.
     */
    @Builder.Default
    @JsonProperty("accountEnabled")
    private Boolean accountEnabled = true;
}

