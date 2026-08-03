package com.iam.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * qcell
 * junction entity for service principal to role assignments
 * manages many-to-many relationship between service principals and roles
 */
@Entity
@Table(name = "ServicePrincipalRoles", schema = "security")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServicePrincipalRole {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    @Column(name = "ServicePrincipalRoleId", updatable = false, nullable = false)
    private UUID servicePrincipalRoleId;

    @Column(name = "ServicePrincipalId", nullable = false)
    private UUID servicePrincipalId;

    @Column(name = "RoleId", nullable = false)
    private UUID roleId;

    @Column(name = "TenantId", nullable = false)
    private UUID tenantId;

    @Column(name = "IsActive", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "IsDeleted", nullable = false)
    @Builder.Default
    private Boolean isDeleted = false;

    @Column(name = "CreatedAtUTC", nullable = false)
    private LocalDateTime createdAtUTC;

    @Column(name = "UpdatedAtUTC", nullable = false)
    private LocalDateTime updatedAtUTC;

    @Column(name = "DeletedAtUTC")
    private LocalDateTime deletedAtUTC;

    @Column(name = "CreatedBy", length = 255)
    private String createdBy;

    @Column(name = "UpdatedBy", length = 255)
    private String updatedBy;

    @Column(name = "DeletedBy", length = 255)
    private String deletedBy;
}

