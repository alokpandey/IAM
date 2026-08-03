package com.iam.repository;

import com.iam.entity.RoleAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * qcell
 * repository for role assignment operations
 * provides methods for role assignment management with tenant isolation
 */
@Repository
public interface RoleAssignmentRepository extends JpaRepository<RoleAssignment, UUID> {

    /**
     * find role assignment by id with tenant isolation
     */
    @Query("SELECT s FROM RoleAssignment s WHERE s.scopeAssignmentId = :assignmentId AND s.tenantId = :tenantId AND s.isDeleted = false")
    Optional<RoleAssignment> findByIdAndTenantId(@Param("assignmentId") UUID assignmentId, @Param("tenantId") UUID tenantId);

    /**
     * find all role assignments for a user
     */
    @Query("SELECT s FROM RoleAssignment s WHERE s.userId = :userId AND s.tenantId = :tenantId AND s.isDeleted = false AND s.isActive = true")
    List<RoleAssignment> findByUserIdAndTenantId(@Param("userId") UUID userId, @Param("tenantId") UUID tenantId);

    /**
     * find all role assignments for a role
     */
    @Query("SELECT s FROM RoleAssignment s WHERE s.roleId = :roleId AND s.tenantId = :tenantId AND s.isDeleted = false AND s.isActive = true")
    List<RoleAssignment> findByRoleIdAndTenantId(@Param("roleId") UUID roleId, @Param("tenantId") UUID tenantId);

    /**
     * find all role assignments for a resource
     */
    @Query("SELECT s FROM RoleAssignment s WHERE s.resourceId = :resourceId AND s.tenantId = :tenantId AND s.isDeleted = false AND s.isActive = true")
    List<RoleAssignment> findByResourceIdAndTenantId(@Param("resourceId") UUID resourceId, @Param("tenantId") UUID tenantId);

    /**
     * find role assignments for a user at a specific resource
     */
    @Query("SELECT s FROM RoleAssignment s WHERE s.userId = :userId AND s.resourceId = :resourceId AND s.tenantId = :tenantId AND s.isDeleted = false AND s.isActive = true")
    List<RoleAssignment> findByUserAndResource(@Param("userId") UUID userId, @Param("resourceId") UUID resourceId, @Param("tenantId") UUID tenantId);

    /**
     * check if user has specific role at specific resource
     */
    @Query("SELECT COUNT(s) > 0 FROM RoleAssignment s WHERE s.userId = :userId AND s.roleId = :roleId AND s.resourceId = :resourceId AND s.tenantId = :tenantId AND s.isDeleted = false AND s.isActive = true")
    boolean existsByUserRoleAndResource(@Param("userId") UUID userId, @Param("roleId") UUID roleId, @Param("resourceId") UUID resourceId, @Param("tenantId") UUID tenantId);

    /**
     * find all assignments for a user with role details (for authorization checks)
     * CRITICAL: must also check that the role and resource are not soft-deleted
     */
    @Query("SELECT s FROM RoleAssignment s " +
           "JOIN FETCH s.role r " +
           "JOIN FETCH s.resource res " +
           "WHERE s.userId = :userId AND s.tenantId = :tenantId " +
           "AND s.isDeleted = false AND s.isActive = true " +
           "AND r.isDeleted = false AND r.isActive = true " +
           "AND res.isDeleted = false AND res.isActive = true")
    List<RoleAssignment> findByUserIdWithRoleAndResource(@Param("userId") UUID userId, @Param("tenantId") UUID tenantId);
}

