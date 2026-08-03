package com.iam.repository;

import com.iam.entity.GroupRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * qcell
 * repository for group role entity with tenant isolation
 * manages group-to-role assignments
 */
@Repository
public interface GroupRoleRepository extends JpaRepository<GroupRole, UUID> {

    /**
     * find all roles for a group with eager fetching of role and resource relationships
     * used for displaying group role assignments with full details
     * CRITICAL: must also check that the group itself is not soft-deleted
     * handles NULL as false for isDeleted (COALESCE)
     */
    @Query("SELECT gr FROM GroupRole gr " +
           "JOIN Group g ON gr.groupId = g.userGroupId " +
           "LEFT JOIN FETCH gr.role " +
           "LEFT JOIN FETCH gr.resource " +
           "WHERE gr.groupId = :groupId AND gr.tenantId = :tenantId " +
           "AND gr.isActive = true AND gr.isDeleted = false " +
           "AND g.isActive = true AND COALESCE(g.isDeleted, false) = false")
    List<GroupRole> findActiveByGroupId(@Param("groupId") UUID groupId, @Param("tenantId") UUID tenantId);

    /**
     * find group roles for multiple groups with eager fetching
     * used for authorization checks when evaluating user's group memberships
     * optimized to avoid N+1 queries
     * CRITICAL: must also check that the groups themselves are not soft-deleted
     * handles NULL as false for isDeleted (COALESCE)
     */
    @Query("SELECT gr FROM GroupRole gr " +
           "JOIN Group g ON gr.groupId = g.userGroupId " +
           "LEFT JOIN FETCH gr.role r " +
           "LEFT JOIN FETCH gr.resource res " +
           "WHERE gr.groupId IN :groupIds AND gr.tenantId = :tenantId " +
           "AND gr.isActive = true AND gr.isDeleted = false " +
           "AND g.isActive = true AND COALESCE(g.isDeleted, false) = false")
    List<GroupRole> findActiveByGroupIdsWithRoleAndResource(@Param("groupIds") List<UUID> groupIds, @Param("tenantId") UUID tenantId);

    /**
     * find specific role assignment for a group at a specific scope
     * used for checking if assignment already exists before creating
     * eagerly fetches group, role, and resource for audit logging
     */
    @Query("SELECT gr FROM GroupRole gr " +
           "LEFT JOIN FETCH gr.group " +
           "LEFT JOIN FETCH gr.role " +
           "LEFT JOIN FETCH gr.resource " +
           "WHERE gr.groupId = :groupId AND gr.roleId = :roleId AND gr.resourceId = :resourceId " +
           "AND gr.tenantId = :tenantId AND gr.isActive = true AND gr.isDeleted = false")
    Optional<GroupRole> findByGroupRoleAndResource(@Param("groupId") UUID groupId,
                                                    @Param("roleId") UUID roleId,
                                                    @Param("resourceId") UUID resourceId,
                                                    @Param("tenantId") UUID tenantId);

    /**
     * find all groups with a specific role at a specific scope
     * used for admin queries to see which groups have access at which scope
     * eagerly fetches group, role, and resource to avoid N+1 queries
     */
    @Query("SELECT gr FROM GroupRole gr " +
           "LEFT JOIN FETCH gr.group " +
           "LEFT JOIN FETCH gr.role " +
           "LEFT JOIN FETCH gr.resource " +
           "WHERE gr.roleId = :roleId AND gr.resourceId = :resourceId " +
           "AND gr.tenantId = :tenantId AND gr.isActive = true AND gr.isDeleted = false")
    List<GroupRole> findByRoleIdAndResource(@Param("roleId") UUID roleId,
                                             @Param("resourceId") UUID resourceId,
                                             @Param("tenantId") UUID tenantId);

    /**
     * check if specific group role assignment exists at a specific scope
     * used for duplicate detection before creating new assignment
     * must match the same predicate as findByGroupRoleAndResource (isActive AND isDeleted)
     */
    @Query("SELECT CASE WHEN COUNT(gr) > 0 THEN true ELSE false END FROM GroupRole gr " +
           "WHERE gr.groupId = :groupId AND gr.roleId = :roleId AND gr.resourceId = :resourceId " +
           "AND gr.tenantId = :tenantId AND gr.isActive = true AND gr.isDeleted = false")
    boolean existsByGroupRoleAndResource(@Param("groupId") UUID groupId,
                                          @Param("roleId") UUID roleId,
                                          @Param("resourceId") UUID resourceId,
                                          @Param("tenantId") UUID tenantId);

    /**
     * find all group roles for a tenant
     */
    @Query("SELECT gr FROM GroupRole gr WHERE gr.tenantId = :tenantId AND gr.isActive = true AND gr.isDeleted = false")
    List<GroupRole> findByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * count roles for a group
     */
    @Query("SELECT COUNT(gr) FROM GroupRole gr WHERE gr.groupId = :groupId AND gr.isActive = true AND gr.isDeleted = false")
    long countRolesByGroupId(@Param("groupId") UUID groupId);

    /**
     * find group role assignment including soft-deleted records
     * used for restoring soft-deleted group role assignments
     * required if UNIQUE constraint exists on (GroupId, RoleId, ResourceId)
     */
    @Query("SELECT gr FROM GroupRole gr " +
           "WHERE gr.groupId = :groupId AND gr.roleId = :roleId AND gr.resourceId = :resourceId " +
           "AND gr.tenantId = :tenantId")
    Optional<GroupRole> findByGroupRoleAndResourceIncludingDeleted(@Param("groupId") UUID groupId,
                                                                     @Param("roleId") UUID roleId,
                                                                     @Param("resourceId") UUID resourceId,
                                                                     @Param("tenantId") UUID tenantId);
}

