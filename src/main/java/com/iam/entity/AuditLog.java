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
 * audit log entity for compliance and security monitoring
 * tracks all important actions in the system
 * mapped to fabric database security.AuditLogs table
 */
@Entity
@Table(name = "AuditLogs", schema = "security")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLog {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    @Column(name = "AuditId", updatable = false, nullable = false)
    private UUID auditId;

    @Column(name = "TenantId", nullable = true)
    private UUID tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "TenantId", insertable = false, updatable = false)
    private Customer customer;

    @Column(name = "ActorUserId")
    private UUID actorUserId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ActorUserId", insertable = false, updatable = false)
    private User user;

    @Column(name = "ActorEmail", length = 255)
    private String actorEmail;

    @Column(name = "EventType", nullable = false, length = 100)
    private String eventType;

    @Column(name = "TargetResourceType", length = 100)
    private String targetResourceType;

    @Column(name = "TargetResourceId", length = 255)
    private String targetResourceId;

    @Column(name = "CorrelationId", length = 255)
    private String correlationId;

    @Column(name = "OldValues", columnDefinition = "NVARCHAR(MAX)")
    private String oldValues;

    @Column(name = "NewValues", columnDefinition = "NVARCHAR(MAX)")
    private String newValues;

    @Column(name = "IpAddress", length = 45)
    private String ipAddress;

    @Column(name = "UserAgent", length = 500)
    private String userAgent;

    @Column(name = "ResultStatus", nullable = false, length = 50)
    @Builder.Default
    private String resultStatus = "SUCCESS";

    @Column(name = "ErrorMessage", columnDefinition = "NVARCHAR(MAX)")
    private String errorMessage;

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
}

