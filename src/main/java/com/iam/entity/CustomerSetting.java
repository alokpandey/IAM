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
 * customer setting entity for customer-specific configuration
 * stores key-value settings per customer
 * mapped to fabric database security.CustomerSettings table with temporal tracking
 */
@Entity
@Table(name = "CustomerSettings", schema = "security")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerSetting {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    @Column(name = "SettingId", updatable = false, nullable = false)
    private UUID settingId;

    @Column(name = "TenantId", nullable = false)
    private UUID tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "TenantId", insertable = false, updatable = false)
    private Customer customer;

    @Column(name = "SettingCategory", length = 100)
    private String settingCategory;

    @Column(name = "SettingKey", nullable = false, length = 100)
    private String settingKey;

    @Column(name = "SettingValue", columnDefinition = "NVARCHAR(MAX)")
    private String settingValue;

    @Column(name = "SettingType", nullable = false, length = 50)
    @Builder.Default
    private String settingType = "STRING";

    @Column(name = "IsEncrypted", nullable = false)
    @Builder.Default
    private Boolean isEncrypted = false;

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

