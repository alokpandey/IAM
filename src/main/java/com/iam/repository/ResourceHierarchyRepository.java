package com.iam.repository;

import com.iam.entity.ResourceHierarchy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * qcell
 * repository for resource hierarchy operations
 * provides methods for hierarchical resource management with tenant isolation
 */
@Repository
public interface ResourceHierarchyRepository extends JpaRepository<ResourceHierarchy, UUID> {

    /**
     * find resource by id with tenant isolation
     */
    @Query("SELECT r FROM ResourceHierarchy r WHERE r.resourceId = :resourceId AND r.tenantId = :tenantId AND r.isDeleted = false")
    Optional<ResourceHierarchy> findByIdAndTenantId(@Param("resourceId") UUID resourceId, @Param("tenantId") UUID tenantId);

    /**
     * find all resources for a tenant
     */
    @Query("SELECT r FROM ResourceHierarchy r WHERE r.tenantId = :tenantId AND r.isDeleted = false ORDER BY r.resourceName")
    List<ResourceHierarchy> findAllByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * find children of a parent resource
     */
    @Query("SELECT r FROM ResourceHierarchy r WHERE r.parentResourceId = :parentId AND r.tenantId = :tenantId AND r.isDeleted = false ORDER BY r.resourceName")
    List<ResourceHierarchy> findChildrenByParentId(@Param("parentId") UUID parentId, @Param("tenantId") UUID tenantId);

    /**
     * find root level resources (no parent) for a tenant
     */
    @Query("SELECT r FROM ResourceHierarchy r WHERE r.parentResourceId IS NULL AND r.tenantId = :tenantId AND r.isDeleted = false ORDER BY r.resourceName")
    List<ResourceHierarchy> findRootResourcesByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * find resources by type for a tenant
     */
    @Query("SELECT r FROM ResourceHierarchy r WHERE r.resourceType = :resourceType AND r.tenantId = :tenantId AND r.isDeleted = false ORDER BY r.resourceName")
    List<ResourceHierarchy> findByResourceTypeAndTenantId(@Param("resourceType") String resourceType, @Param("tenantId") UUID tenantId);



    /**
     * check if resource name exists under same parent
     */
    @Query("SELECT COUNT(r) > 0 FROM ResourceHierarchy r WHERE r.resourceName = :resourceName AND r.parentResourceId = :parentId AND r.tenantId = :tenantId AND r.isDeleted = false")
    boolean existsByNameAndParent(@Param("resourceName") String resourceName, @Param("parentId") UUID parentId, @Param("tenantId") UUID tenantId);

    /**
     * check if resource name exists at root level
     */
    @Query("SELECT COUNT(r) > 0 FROM ResourceHierarchy r WHERE r.resourceName = :resourceName AND r.parentResourceId IS NULL AND r.tenantId = :tenantId AND r.isDeleted = false")
    boolean existsByNameAtRoot(@Param("resourceName") String resourceName, @Param("tenantId") UUID tenantId);

    /**
     * check if target resource is a descendant of ancestor resource using recursive query
     * uses native SQL with recursive CTE to traverse the hierarchy
     */
    @Query(value = """
        WITH ResourceHierarchyCTE AS (
            -- anchor: start with the target resource
            SELECT ResourceId, ParentResourceId, 0 AS Level
            FROM security.Resources
            WHERE ResourceId = :targetResourceId AND TenantId = :tenantId AND IsDeleted = 0

            UNION ALL

            -- recursive: traverse up the parent chain
            SELECT r.ResourceId, r.ParentResourceId, cte.Level + 1
            FROM security.Resources r
            INNER JOIN ResourceHierarchyCTE cte ON r.ResourceId = cte.ParentResourceId
            WHERE r.TenantId = :tenantId AND r.IsDeleted = 0
        )
        SELECT CASE WHEN EXISTS (
            SELECT 1 FROM ResourceHierarchyCTE WHERE ResourceId = :ancestorResourceId
        ) THEN 1 ELSE 0 END
        """, nativeQuery = true)
    int isDescendantOf(@Param("targetResourceId") UUID targetResourceId,
                       @Param("ancestorResourceId") UUID ancestorResourceId,
                       @Param("tenantId") UUID tenantId);

    /**
     * get all descendants of a resource using recursive query
     * returns all child resources at any depth below the parent
     */
    @Query(value = """
        WITH ResourceHierarchyCTE AS (
            -- anchor: start with the parent resource
            SELECT ResourceId, ParentResourceId, ResourceName, ResourceType, Description, 0 AS Level
            FROM security.Resources
            WHERE ResourceId = :parentResourceId AND TenantId = :tenantId AND IsDeleted = 0

            UNION ALL

            -- recursive: get all children
            SELECT r.ResourceId, r.ParentResourceId, r.ResourceName, r.ResourceType, r.Description, cte.Level + 1
            FROM security.Resources r
            INNER JOIN ResourceHierarchyCTE cte ON r.ParentResourceId = cte.ResourceId
            WHERE r.TenantId = :tenantId AND r.IsDeleted = 0
        )
        SELECT ResourceId FROM ResourceHierarchyCTE WHERE Level > 0 ORDER BY Level, ResourceName
        """, nativeQuery = true)
    List<UUID> findAllDescendantIds(@Param("parentResourceId") UUID parentResourceId,
                                     @Param("tenantId") UUID tenantId);
}

