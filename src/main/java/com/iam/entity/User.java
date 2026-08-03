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
 * user entity with identity provider sync tracking
 * stores user metadata and sync status for dual-write pattern
 * mapped to fabric database security.Users table with temporal tracking
 * note: detailed user fields (givenName, surname, etc.) are fetched from azure ad graph api only
 */
@Entity
@Table(name = "Users", schema = "security")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    @Column(name = "UserId", updatable = false, nullable = false)
    private UUID userId;

    @Column(name = "TenantId", nullable = false)
    private UUID tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "TenantId", insertable = false, updatable = false)
    private Customer customer;

    @Column(name = "IdentityProviderObjectId", nullable = false)
    private UUID identityProviderObjectId;

    @Column(name = "IdentityProvider", nullable = false, length = 50)
    @Builder.Default
    private String identityProvider = "AzureAD";

    @Column(name = "Email", nullable = false, length = 255)
    private String email;

    @Column(name = "DisplayName", nullable = false, length = 255)
    private String displayName;

    @Column(name = "IdentityProviderSyncStatus", nullable = false, length = 50)
    @Builder.Default
    private String identityProviderSyncStatus = "PENDING";

    @Column(name = "IdentityProviderLastSyncedAt")
    private LocalDateTime identityProviderLastSyncedAt;

    @Column(name = "AccountEnabled", nullable = false)
    @Builder.Default
    private Boolean accountEnabled = true;

    @Column(name = "IsActive", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "IsDeleted", nullable = false)
    @Builder.Default
    private Boolean isDeleted = false;

    @Column(name = "DeletedAtUTC")
    private LocalDateTime deletedAtUTC;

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

