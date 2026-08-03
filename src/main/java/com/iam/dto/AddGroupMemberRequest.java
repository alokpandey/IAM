package com.iam.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * qcell
 * request dto for adding a user to a group
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddGroupMemberRequest {

    /**
     * user id to add to the group
     */
    @NotNull(message = "userId is required")
    @JsonProperty("userId")
    private UUID userId;
}

