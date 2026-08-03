package com.iam.repository;

import com.iam.entity.ServicePrincipalRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * qcell
 * repository for service principal role assignments
 * manages many-to-many relationship between service principals and roles
 */
@Repository
public interface ServicePrincipalRoleRepository extends JpaRepository<ServicePrincipalRole, UUID> {

    /**
     * find all roles for a service principal
     */
    @Query("SELECT spr FROM ServicePrincipalRole spr WHERE spr.servicePrincipalId = :servicePrincipalId AND spr.isDeleted = false")
    List<ServicePrincipalRole> findByServicePrincipalId(@Param("servicePrincipalId") UUID servicePrincipalId);

    /**
     * find all active roles for a service principal
     */
    @Query("SELECT spr FROM ServicePrincipalRole spr WHERE spr.servicePrincipalId = :servicePrincipalId AND spr.isActive = true AND spr.isDeleted = false")
    List<ServicePrincipalRole> findActiveByServicePrincipalId(@Param("servicePrincipalId") UUID servicePrincipalId);

    /**
     * find all service principals with a specific role
     */
    @Query("SELECT spr FROM ServicePrincipalRole spr WHERE spr.roleId = :roleId AND spr.isDeleted = false")
    List<ServicePrincipalRole> findByRoleId(@Param("roleId") UUID roleId);

    /**
     * soft delete all roles for a service principal
     */
    @Modifying
    @Query("UPDATE ServicePrincipalRole spr SET spr.isDeleted = true, spr.deletedAtUTC = CURRENT_TIMESTAMP WHERE spr.servicePrincipalId = :servicePrincipalId")
    void softDeleteByServicePrincipalId(@Param("servicePrincipalId") UUID servicePrincipalId);

    /**
     * check if service principal has a specific role
     */
    @Query("SELECT CASE WHEN COUNT(spr) > 0 THEN true ELSE false END FROM ServicePrincipalRole spr " +
           "WHERE spr.servicePrincipalId = :servicePrincipalId AND spr.roleId = :roleId AND spr.isActive = true AND spr.isDeleted = false")
    boolean hasRole(@Param("servicePrincipalId") UUID servicePrincipalId, @Param("roleId") UUID roleId);
}

