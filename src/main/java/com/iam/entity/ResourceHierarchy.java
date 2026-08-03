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
 * resource hierarchy entity for hierarchical rbac
 * stores organizational resource structure (organization -> country -> region -> site -> device)
 * mapped to fabric database security.Resources table with temporal tracking
 */
@Entity
@Table(name = "Resources", schema = "security")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResourceHierarchy {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    @Column(name = "ResourceId", updatable = false, nullable = false)
    private UUID resourceId;

    @Column(name = "TenantId", nullable = false)
    private UUID tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "TenantId", insertable = false, updatable = false)
    private Customer customer;

    /**
     * parent resource id for hierarchical structure
     * null for root level resources (tenant level)
     */
    @Column(name = "ParentResourceId")
    private UUID parentResourceId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ParentResourceId", insertable = false, updatable = false)
    private ResourceHierarchy parentResource;

    /**
     * resource type: TENANT, REGION, SITE, DEVICE
     */
    @Column(name = "ResourceType", nullable = false, length = 50)
    private String resourceType;

    /**
     * unique resource name within parent scope
     */
    @Column(name = "ResourceName", nullable = false, length = 255)
    private String resourceName;

    /**
     * optional resource description
     */
    @Column(name = "Description", length = 1000)
    private String description;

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

    @Column(name = "CreatedBy", nullable = false, length = 255)
    private String createdBy;

    @Column(name = "UpdatedAtUTC", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAtUTC = LocalDateTime.now();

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

