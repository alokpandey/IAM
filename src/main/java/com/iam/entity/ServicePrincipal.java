package com.iam.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * qcell
 * entity representing service principal metadata
 * stores metadata only - never stores client secrets
 * roles are stored in ServicePrincipalRoles junction table
 */
@Entity
@Table(name = "ServicePrincipals", schema = "security")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServicePrincipal {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    @Column(name = "ServicePrincipalId", updatable = false, nullable = false)
    private UUID servicePrincipalId;

    @Column(name = "TenantId")
    private UUID tenantId; // nullable - null for system-scoped SPs

    @Column(name = "ClientId", nullable = false, unique = true, length = 100)
    private String clientId;

    @Column(name = "DisplayName", nullable = false, length = 255)
    private String displayName;

    @Column(name = "Description", length = 1000)
    private String description;

    @Column(name = "PrincipalType", nullable = false, length = 50)
    private String principalType; // "service" or "ai_agent"

    @Column(name = "Scope", nullable = false, length = 50)
    @Builder.Default
    private String scope = "customer"; // "customer" or "system"

    @Column(name = "ObjectId", length = 100)
    private String objectId;

    @Column(name = "SecretExpiresAt")
    private LocalDateTime secretExpiresAt;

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

