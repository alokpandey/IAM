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
 * user session entity for session tracking and security monitoring
 * tracks active login sessions for security purposes
 * mapped to fabric database security.UserSessions table with temporal tracking
 * note: fabric schema does not have session_token field - using sessionId as unique identifier
 */
@Entity
@Table(name = "UserSessions", schema = "security")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserSession {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    @Column(name = "SessionId", updatable = false, nullable = false)
    private UUID sessionId;

    @Column(name = "TenantId", nullable = false)
    private UUID tenantId;

    @Column(name = "UserId", nullable = false)
    private UUID userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "UserId", insertable = false, updatable = false)
    private User user;

    @Column(name = "IpAddress", length = 45)
    private String ipAddress;

    @Column(name = "UserAgent", length = 500)
    private String userAgent;

    @Column(name = "DeviceType", length = 50)
    private String deviceType;

    @Column(name = "ExpiresAtUTC", nullable = false)
    private LocalDateTime expiresAtUTC;

    @Column(name = "LastActivityAtUTC", nullable = false)
    @Builder.Default
    private LocalDateTime lastActivityAtUTC = LocalDateTime.now();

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
        this.lastActivityAtUTC = LocalDateTime.now();
        this.updatedAtUTC = LocalDateTime.now();
    }
}

