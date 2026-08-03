package com.iam.repository;

import com.iam.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * qcell
 * repository for user role entity
 * manages role assignments for users
 */
@Repository
public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {

    /**
     * find all active roles for a user
     */
    @Query("SELECT ur FROM UserRole ur WHERE ur.userId = :userId AND ur.isActive = true AND ur.isDeleted = false")
    List<UserRole> findActiveByUserId(@Param("userId") UUID userId);

    /**
     * find specific role for a user
     */
    @Query("SELECT ur FROM UserRole ur WHERE ur.userId = :userId AND ur.roleName = :roleName AND ur.isActive = true AND ur.isDeleted = false")
    Optional<UserRole> findByUserIdAndRoleName(@Param("userId") UUID userId, @Param("roleName") String roleName);

    /**
     * find all users with a specific role
     */
    @Query("SELECT ur FROM UserRole ur WHERE ur.roleName = :roleName AND ur.isActive = true AND ur.isDeleted = false")
    List<UserRole> findByRoleName(@Param("roleName") String roleName);

    /**
     * check if user has a specific role
     */
    @Query("SELECT CASE WHEN COUNT(ur) > 0 THEN true ELSE false END FROM UserRole ur " +
           "WHERE ur.userId = :userId AND ur.roleName = :roleName AND ur.isActive = true AND ur.isDeleted = false")
    boolean hasRole(@Param("userId") UUID userId, @Param("roleName") String roleName);

    /**
     * find all roles for a tenant
     */
    @Query("SELECT ur FROM UserRole ur WHERE ur.tenantId = :tenantId AND ur.isActive = true AND ur.isDeleted = false")
    List<UserRole> findByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * delete role assignment
     */
    @Query("DELETE FROM UserRole ur WHERE ur.userId = :userId AND ur.roleName = :roleName")
    void deleteByUserIdAndRoleName(@Param("userId") UUID userId, @Param("roleName") String roleName);
}

