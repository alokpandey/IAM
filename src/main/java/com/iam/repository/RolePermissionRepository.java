package com.iam.repository;

import com.iam.entity.RolePermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * qcell
 * repository for role permission entity
 * provides crud operations for role permission management
 */
@Repository
public interface RolePermissionRepository extends JpaRepository<RolePermission, UUID> {

    /**
     * find all permissions for a role
     */
    @Query("SELECT rp FROM RolePermission rp WHERE rp.roleId = :roleId AND rp.isDeleted = false")
    List<RolePermission> findByRoleId(@Param("roleId") UUID roleId);

    /**
     * find all active permissions for a role
     */
    @Query("SELECT rp FROM RolePermission rp WHERE rp.roleId = :roleId AND rp.isActive = true AND rp.isDeleted = false")
    List<RolePermission> findActiveByRoleId(@Param("roleId") UUID roleId);

    /**
     * delete all permissions for a role
     */
    @Modifying
    @Query("UPDATE RolePermission rp SET rp.isDeleted = true, rp.deletedAtUTC = CURRENT_TIMESTAMP WHERE rp.roleId = :roleId")
    void softDeleteByRoleId(@Param("roleId") UUID roleId);
}

