package com.iam.repository;

import com.iam.entity.CustomerSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * qcell
 * repository for customer setting entity with tenant isolation
 * manages tenant-specific configuration
 */
@Repository
public interface CustomerSettingRepository extends JpaRepository<CustomerSetting, UUID> {

    /**
     * find setting by tenant id and key (tenant isolation)
     */
    @Query("SELECT cs FROM CustomerSetting cs WHERE cs.tenantId = :tenantId AND cs.settingKey = :settingKey AND cs.isDeleted = false")
    Optional<CustomerSetting> findByCustomerIdAndSettingKey(@Param("tenantId") UUID tenantId,
                                                              @Param("settingKey") String settingKey);

    /**
     * find all settings for a tenant (tenant isolation)
     */
    @Query("SELECT cs FROM CustomerSetting cs WHERE cs.tenantId = :tenantId AND cs.isDeleted = false ORDER BY cs.settingKey")
    List<CustomerSetting> findAllByCustomerId(@Param("tenantId") UUID tenantId);

    /**
     * find settings by type for a tenant (tenant isolation)
     */
    @Query("SELECT cs FROM CustomerSetting cs WHERE cs.tenantId = :tenantId AND cs.settingType = :settingType AND cs.isDeleted = false ORDER BY cs.settingKey")
    List<CustomerSetting> findByCustomerIdAndSettingType(@Param("tenantId") UUID tenantId,
                                                           @Param("settingType") String settingType);

    /**
     * find settings by category for a tenant (tenant isolation)
     */
    @Query("SELECT cs FROM CustomerSetting cs WHERE cs.tenantId = :tenantId AND cs.settingCategory = :category AND cs.isDeleted = false ORDER BY cs.settingKey")
    List<CustomerSetting> findByCustomerIdAndCategory(@Param("tenantId") UUID tenantId,
                                                        @Param("category") String category);

    /**
     * check if setting exists for tenant (tenant isolation)
     */
    @Query("SELECT CASE WHEN COUNT(cs) > 0 THEN true ELSE false END FROM CustomerSetting cs " +
           "WHERE cs.tenantId = :tenantId AND cs.settingKey = :settingKey AND cs.isDeleted = false")
    boolean existsByCustomerIdAndSettingKey(@Param("tenantId") UUID tenantId, @Param("settingKey") String settingKey);

    /**
     * soft delete setting by tenant id and key (tenant isolation)
     */
    @Modifying
    @Query("UPDATE CustomerSetting cs SET cs.isDeleted = true, cs.deletedAtUTC = CURRENT_TIMESTAMP WHERE cs.tenantId = :tenantId AND cs.settingKey = :settingKey")
    void deleteByCustomerIdAndSettingKey(@Param("tenantId") UUID tenantId, @Param("settingKey") String settingKey);

    /**
     * count settings for a tenant (tenant isolation)
     */
    @Query("SELECT COUNT(cs) FROM CustomerSetting cs WHERE cs.tenantId = :tenantId AND cs.isDeleted = false")
    long countByCustomerId(@Param("tenantId") UUID tenantId);
}

