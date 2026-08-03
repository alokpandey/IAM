package com.iam.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.GenericGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * qcell
 * user group entity for user-to-group mappings
 * stores which users belong to which groups
 * mapped to fabric database security.UserGroupMembers table with temporal tracking
 */
@Entity
@Table(name = "UserGroupMembers", schema = "security")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserGroup {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    @Column(name = "UserGroupMemberId", updatable = false, nullable = false)
    private UUID userGroupMemberId;

    @Column(name = "TenantId", nullable = false)
    private UUID tenantId;

    @Column(name = "UserGroupId", nullable = false)
    private UUID userGroupId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "UserGroupId", insertable = false, updatable = false)
    private Group group;

    @Column(name = "UserId", nullable = false)
    private UUID userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "UserId", insertable = false, updatable = false)
    private User user;

    @Column(name = "IsActive", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "IsDeleted", nullable = false)
    @Builder.Default
    private Boolean isDeleted = false;

    @Column(name = "DeletedAtUTC")
    private LocalDateTime deletedAtUTC;

    @Column(name = "DeletedBy", length = 255)
    private String deletedBy;

    @Column(name = "CreatedAtUTC", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAtUTC = LocalDateTime.now();

    @Column(name = "UpdatedAtUTC", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAtUTC = LocalDateTime.now();

    @Column(name = "CreatedBy", nullable = false, length = 255)
    private String createdBy;

    @Column(name = "UpdatedBy", nullable = false, length = 255)
    private String updatedBy;

    // temporal table columns - managed by sql server
    @Column(name = "ValidFrom", nullable = false, insertable = false, updatable = false)
    private LocalDateTime validFrom;

    @Column(name = "ValidTo", nullable = false, insertable = false, updatable = false)
    private LocalDateTime validTo;

    @PreUpdate
    protected void onUpdate() {
        this.updatedAtUTC = LocalDateTime.now();
    }
}

