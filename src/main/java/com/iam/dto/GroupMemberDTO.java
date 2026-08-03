package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * qcell
 * response dto for group member
 * includes member information and membership metadata
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class GroupMemberDTO {

    /**
     * membership id
     */
    @JsonProperty("membershipId")
    private UUID membershipId;

    /**
     * group id
     */
    @JsonProperty("groupId")
    private UUID groupId;

    /**
     * user id
     */
    @JsonProperty("userId")
    private UUID userId;

    /**
     * user email
     */
    @JsonProperty("userEmail")
    private String userEmail;

    /**
     * user display name
     */
    @JsonProperty("displayName")
    private String displayName;

    /**
     * whether membership is active
     */
    @JsonProperty("isActive")
    private Boolean isActive;

    /**
     * when user was added to group
     */
    @JsonProperty("createdAtUTC")
    private LocalDateTime createdAtUTC;

    /**
     * who added the user to group
     */
    @JsonProperty("createdBy")
    private String createdBy;
}

