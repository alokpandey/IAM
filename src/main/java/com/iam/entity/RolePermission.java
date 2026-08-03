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
 * role permission entity for rbac
 * stores individual permissions assigned to roles
 * mapped to fabric database security.RolePermissions table with temporal tracking
 */
@Entity
@Table(name = "RolePermissions", schema = "security")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RolePermission {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    @Column(name = "RolePermissionId", updatable = false, nullable = false)
    private UUID rolePermissionId;

    /**
     * tenant id - nullable for system role permissions
     */
    @Column(name = "TenantId")
    private UUID tenantId;

    @Column(name = "RoleId", nullable = false)
    private UUID roleId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "RoleId", insertable = false, updatable = false)
    private Role role;

    /**
     * permission action in format: resource.action
     * examples: device.read, site.write, device.control
     */
    @Column(name = "PermissionAction", nullable = false, length = 100)
    private String permissionAction;

    /**
     * optional resource type to scope permission
     * examples: DEVICE, SITE, REGION
     */
    @Column(name = "ResourceType", length = 100)
    private String resourceType;

    /**
     * optional json conditions for abac support
     * example: {"deviceType": "UPS"}
     * stored as JSON type in database
     */
    @Column(name = "Conditions", columnDefinition = "json")
    private String conditions;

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

