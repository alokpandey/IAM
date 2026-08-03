/**
 * qcell
 * user response dto with azure ad details
 */
package com.qcell.iam.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * response object containing user details from azure ad.
 * includes standard properties and custom extension attributes.
 * 
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserResponse {

    /**
     * database id (internal identifier for api operations).
     */
    @JsonProperty("databaseId")
    private String databaseId;

    /**
     * azure ad object id (unique identifier).
     */
    @JsonProperty("id")
    private String id;

    /**
     * user's email address.
     */
    @JsonProperty("email")
    private String email;

    /**
     * user principal name in azure ad.
     */
    @JsonProperty("userPrincipalName")
    private String userPrincipalName;

    /**
     * user's display name.
     */
    @JsonProperty("displayName")
    private String displayName;

    /**
     * user's given name (first name).
     */
    @JsonProperty("givenName")
    private String givenName;

    /**
     * user's surname (last name).
     */
    @JsonProperty("surname")
    private String surname;

    /**
     * whether the user account is enabled.
     */
    @JsonProperty("accountEnabled")
    private Boolean accountEnabled;

    /**
     * custom extension attributes for abac.
     */
    @JsonProperty("extensionAttributes")
    private Map<String, String> extensionAttributes;

    /**
     * job title of the user.
     */
    @JsonProperty("jobTitle")
    private String jobTitle;

    /**
     * department the user belongs to.
     */
    @JsonProperty("department")
    private String department;

    /**
     * office location of the user.
     */
    @JsonProperty("officeLocation")
    private String officeLocation;

    /**
     * mobile phone number.
     */
    @JsonProperty("mobilePhone")
    private String mobilePhone;

    /**
     * business phone number.
     */
    @JsonProperty("businessPhone")
    private String businessPhone;

    /**
     * timestamp when the user was created in azure ad.
     */
    @JsonProperty("createdDateTime")
    private OffsetDateTime createdDateTime;

    /**
     * timestamp when the user was last modified.
     */
    @JsonProperty("lastModifiedDateTime")
    private OffsetDateTime lastModifiedDateTime;
}

