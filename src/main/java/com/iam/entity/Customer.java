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
 * customer entity representing organization/tenant in the system
 * each customer is isolated using tenant_id in all queries
 * mapped to fabric database security.Customers table with temporal tracking
 */
@Entity
@Table(name = "Customers", schema = "security")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Customer {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    @Column(name = "TenantId", updatable = false, nullable = false)
    private UUID tenantId;

    @Column(name = "OrganizationKey", length = 50)
    private String organizationKey;

    @Column(name = "OrganizationName", nullable = false, length = 255)
    private String organizationName;

    @Column(name = "SubscriptionTier", nullable = false, length = 50)
    @Builder.Default
    private String subscriptionTier = "BASIC";

    @Column(name = "MaxUsers", nullable = false)
    @Builder.Default
    private Integer maxUsers = 100;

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

