package com.iam.repository;

import com.iam.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * qcell
 * repository for role entity
 * provides crud operations for role management
 */
@Repository
public interface RoleRepository extends JpaRepository<Role, UUID> {

    /**
     * find role by name within tenant
     */
    @Query("SELECT r FROM Role r WHERE r.roleName = :roleName AND r.tenantId = :tenantId AND r.isDeleted = false")
    Optional<Role> findByRoleNameAndTenantId(@Param("roleName") String roleName, @Param("tenantId") UUID tenantId);

    /**
     * check if role name exists within tenant
     */
    @Query("SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END FROM Role r WHERE r.roleName = :roleName AND r.tenantId = :tenantId AND r.isDeleted = false")
    boolean existsByRoleNameAndTenantId(@Param("roleName") String roleName, @Param("tenantId") UUID tenantId);

    /**
     * check if system role name exists (where tenantId is NULL)
     * uses IS NULL since = NULL evaluates to UNKNOWN in SQL
     */
    @Query("SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END FROM Role r WHERE r.roleName = :roleName AND r.tenantId IS NULL AND r.isDeleted = false")
    boolean existsByRoleNameAndTenantIdIsNull(@Param("roleName") String roleName);

    /**
     * find all active roles for tenant with permissions eagerly loaded
     */
    @Query("SELECT r FROM Role r LEFT JOIN FETCH r.permissions WHERE r.tenantId = :tenantId AND r.isActive = true AND r.isDeleted = false")
    List<Role> findAllActiveByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * find role by id and tenant
     */
    @Query("SELECT r FROM Role r WHERE r.roleId = :roleId AND r.tenantId = :tenantId AND r.isDeleted = false")
    Optional<Role> findByRoleIdAndTenantId(@Param("roleId") UUID roleId, @Param("tenantId") UUID tenantId);

    /**
     * find all system roles with permissions eagerly loaded
     */
    @Query("SELECT r FROM Role r LEFT JOIN FETCH r.permissions WHERE r.isSystemRole = true AND r.isActive = true AND r.isDeleted = false")
    List<Role> findAllSystemRoles();

    /**
     * find system role by name
     */
    @Query("SELECT r FROM Role r WHERE r.roleName = :roleName AND r.isSystemRole = true AND r.isActive = true AND r.isDeleted = false")
    Optional<Role> findSystemRoleByName(@Param("roleName") String roleName);

    /**
     * find all active roles applicable to a specific scope type
     * uses native query to check if scope exists in json array
     * for sql server, we use json functions to check array membership
     */
    @Query(value = "SELECT r.* FROM security.Roles r " +
            "WHERE r.IsActive = 1 " +
            "AND r.IsDeleted = 0 " +
            "AND (:tenantId IS NULL OR r.TenantId = :tenantId OR r.IsSystemRole = 1) " +
            "AND EXISTS (" +
            "  SELECT 1 FROM OPENJSON(r.ApplicableScopes) " +
            "  WHERE value = :scopeType" +
            ")",
            nativeQuery = true)
    List<Role> findByScopeType(@Param("scopeType") String scopeType, @Param("tenantId") UUID tenantId);
}

