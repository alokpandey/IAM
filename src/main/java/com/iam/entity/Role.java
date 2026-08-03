package com.iam.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.GenericGenerator;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * qcell
 * role entity for scope-based hierarchical rbac
 * stores role definitions with applicable scopes
 * mapped to fabric database security.Roles table with temporal tracking
 */
@Entity
@Table(name = "Roles", schema = "security")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Role {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    @Column(name = "RoleId", updatable = false, nullable = false)
    private UUID roleId;

    @Column(name = "TenantId") // nullable for system roles
    private UUID tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "TenantId", insertable = false, updatable = false)
    private Customer customer;

    @Column(name = "RoleName", nullable = false, length = 255)
    private String roleName;

    @Column(name = "Description", length = 1000)
    private String description;

    /**
     * json array of scope types where this role can be assigned
     * example: ["ORGANIZATION", "COUNTRY", "REGION", "SITE", "DEVICE"]
     * stored as JSON type in database
     */
    @Column(name = "ApplicableScopes", columnDefinition = "json")
    private String applicableScopes;

    @Column(name = "IsSystemRole", nullable = false)
    @Builder.Default
    private Boolean isSystemRole = false;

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

    // one-to-many relationship with permissions
    @OneToMany(mappedBy = "role", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<RolePermission> permissions = new ArrayList<>();

    @PreUpdate
    protected void onUpdate() {
        this.updatedAtUTC = LocalDateTime.now();
    }

    /**
     * helper method to add permission to role
     */
    public void addPermission(RolePermission permission) {
        permissions.add(permission);
        permission.setRole(this);
    }

    /**
     * helper method to remove permission from role
     */
    public void removePermission(RolePermission permission) {
        permissions.remove(permission);
        permission.setRole(null);
    }
}

