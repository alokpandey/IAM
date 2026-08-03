package com.iam.repository;

import com.iam.entity.Group;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * qcell
 * repository for group entity with tenant isolation
 * manages user groups for organizing users
 */
@Repository
public interface GroupRepository extends JpaRepository<Group, UUID> {

    /**
     * find group by id and tenant id (tenant isolation)
     */
    @Query("SELECT g FROM Group g WHERE g.userGroupId = :groupId AND g.tenantId = :tenantId AND g.isDeleted = false")
    Optional<Group> findByGroupIdAndTenantId(@Param("groupId") UUID groupId, @Param("tenantId") UUID tenantId);

    /**
     * find group by name and tenant id (tenant isolation)
     */
    @Query("SELECT g FROM Group g WHERE g.groupName = :groupName AND g.tenantId = :tenantId AND g.isDeleted = false")
    Optional<Group> findByGroupNameAndTenantId(@Param("groupName") String groupName, @Param("tenantId") UUID tenantId);

    /**
     * find group by name and tenant id including soft-deleted groups (tenant isolation)
     */
    @Query("SELECT g FROM Group g WHERE g.groupName = :groupName AND g.tenantId = :tenantId")
    Optional<Group> findByGroupNameAndTenantIdIncludingDeleted(@Param("groupName") String groupName, @Param("tenantId") UUID tenantId);

    /**
     * find all groups for a tenant (tenant isolation)
     */
    @Query("SELECT g FROM Group g WHERE g.tenantId = :tenantId AND g.isDeleted = false ORDER BY g.groupName")
    List<Group> findAllByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * find active groups for a tenant (tenant isolation)
     */
    @Query("SELECT g FROM Group g WHERE g.tenantId = :tenantId AND g.isActive = true AND g.isDeleted = false ORDER BY g.groupName")
    List<Group> findActiveByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * check if group name exists for tenant (tenant isolation)
     */
    @Query("SELECT CASE WHEN COUNT(g) > 0 THEN true ELSE false END FROM Group g " +
           "WHERE g.groupName = :groupName AND g.tenantId = :tenantId AND g.isDeleted = false")
    boolean existsByGroupNameAndTenantId(@Param("groupName") String groupName, @Param("tenantId") UUID tenantId);

    /**
     * count groups for a tenant (tenant isolation)
     */
    @Query("SELECT COUNT(g) FROM Group g WHERE g.tenantId = :tenantId AND g.isDeleted = false")
    long countByTenantId(@Param("tenantId") UUID tenantId);
}

