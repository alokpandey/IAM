package com.iam.repository;

import com.iam.entity.UserGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * qcell
 * repository for user group entity with tenant isolation
 * manages user-to-group mappings
 */
@Repository
public interface UserGroupRepository extends JpaRepository<UserGroup, UUID> {

    /**
     * find all groups for a user with tenant isolation
     * CRITICAL: must include tenantId to prevent cross-tenant permission leaks
     * CRITICAL: must also check that the group itself is not soft-deleted
     * handles NULL as false for isDeleted (COALESCE)
     */
    @Query("SELECT ug FROM UserGroup ug " +
           "JOIN Group g ON ug.userGroupId = g.userGroupId " +
           "WHERE ug.userId = :userId AND ug.tenantId = :tenantId " +
           "AND ug.isActive = true AND ug.isDeleted = false " +
           "AND g.isActive = true AND COALESCE(g.isDeleted, false) = false")
    List<UserGroup> findActiveByUserId(@Param("userId") UUID userId, @Param("tenantId") UUID tenantId);

    /**
     * find all users in a group
     * must also check that the group itself is not soft-deleted
     * handles NULL as false for isDeleted (COALESCE)
     */
    @Query("SELECT ug FROM UserGroup ug " +
           "JOIN Group g ON ug.userGroupId = g.userGroupId " +
           "WHERE ug.userGroupId = :groupId " +
           "AND ug.isActive = true AND ug.isDeleted = false " +
           "AND g.isActive = true AND COALESCE(g.isDeleted, false) = false")
    List<UserGroup> findActiveByGroupId(@Param("groupId") UUID groupId);

    /**
     * find specific user-group mapping
     */
    @Query("SELECT ug FROM UserGroup ug WHERE ug.userId = :userId AND ug.userGroupId = :groupId AND ug.isActive = true AND ug.isDeleted = false")
    Optional<UserGroup> findByUserIdAndGroupId(@Param("userId") UUID userId, @Param("groupId") UUID groupId);

    /**
     * check if user is in group
     */
    @Query("SELECT CASE WHEN COUNT(ug) > 0 THEN true ELSE false END FROM UserGroup ug " +
           "WHERE ug.userId = :userId AND ug.userGroupId = :groupId AND ug.isActive = true AND ug.isDeleted = false")
    boolean isUserInGroup(@Param("userId") UUID userId, @Param("groupId") UUID groupId);

    /**
     * find all user-group mappings for a tenant
     */
    @Query("SELECT ug FROM UserGroup ug WHERE ug.tenantId = :tenantId AND ug.isDeleted = false")
    List<UserGroup> findByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * count users in a group
     */
    @Query("SELECT COUNT(ug) FROM UserGroup ug WHERE ug.userGroupId = :groupId AND ug.isActive = true AND ug.isDeleted = false")
    long countUsersByGroupId(@Param("groupId") UUID groupId);

    /**
     * find user-group mapping including soft-deleted records
     * used for restoring soft-deleted memberships
     * required due to UNIQUE constraint on (UserGroupId, UserId)
     */
    @Query("SELECT ug FROM UserGroup ug WHERE ug.userId = :userId AND ug.userGroupId = :groupId")
    Optional<UserGroup> findByUserIdAndGroupIdIncludingDeleted(@Param("userId") UUID userId, @Param("groupId") UUID groupId);
}

