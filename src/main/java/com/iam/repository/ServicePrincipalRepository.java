package com.iam.repository;

import com.iam.entity.ServicePrincipal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * qcell
 * repository for service principal entity
 * provides crud operations for service principal management with tenant isolation
 */
@Repository
public interface ServicePrincipalRepository extends JpaRepository<ServicePrincipal, UUID> {

    /**
     * find service principal by client id
     */
    @Query("SELECT sp FROM ServicePrincipal sp WHERE sp.clientId = :clientId AND sp.isDeleted = false")
    Optional<ServicePrincipal> findByClientId(@Param("clientId") String clientId);

    /**
     * find all service principals for a tenant
     */
    @Query("SELECT sp FROM ServicePrincipal sp WHERE sp.tenantId = :tenantId AND sp.isDeleted = false ORDER BY sp.createdAtUTC DESC")
    List<ServicePrincipal> findAllByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * find all active service principals for a tenant
     */
    @Query("SELECT sp FROM ServicePrincipal sp WHERE sp.tenantId = :tenantId AND sp.isActive = true AND sp.isDeleted = false ORDER BY sp.createdAtUTC DESC")
    List<ServicePrincipal> findActiveByTenantId(@Param("tenantId") UUID tenantId);

    /**
     * find service principals by type for a tenant
     */
    @Query("SELECT sp FROM ServicePrincipal sp WHERE sp.tenantId = :tenantId AND sp.principalType = :principalType AND sp.isDeleted = false ORDER BY sp.createdAtUTC DESC")
    List<ServicePrincipal> findByTenantIdAndPrincipalType(@Param("tenantId") UUID tenantId, @Param("principalType") String principalType);

    /**
     * check if client id exists
     */
    @Query("SELECT CASE WHEN COUNT(sp) > 0 THEN true ELSE false END FROM ServicePrincipal sp WHERE sp.clientId = :clientId AND sp.isDeleted = false")
    boolean existsByClientId(@Param("clientId") String clientId);

    /**
     * find service principal by id and tenant (tenant isolation)
     */
    @Query("SELECT sp FROM ServicePrincipal sp WHERE sp.servicePrincipalId = :servicePrincipalId AND sp.tenantId = :tenantId AND sp.isDeleted = false")
    Optional<ServicePrincipal> findByIdAndTenantId(@Param("servicePrincipalId") UUID servicePrincipalId, @Param("tenantId") UUID tenantId);

    /**
     * find service principals by tenant id or system scope
     * returns customer-scoped SPs for the given tenant + all system-scoped SPs
     */
    @Query("SELECT sp FROM ServicePrincipal sp WHERE (sp.tenantId = :tenantId OR sp.scope = 'system') AND sp.isDeleted = false ORDER BY sp.scope, sp.createdAtUTC DESC")
    List<ServicePrincipal> findByTenantIdOrSystemScope(@Param("tenantId") UUID tenantId);

    /**
     * find all system-scoped service principals
     */
    @Query("SELECT sp FROM ServicePrincipal sp WHERE sp.scope = 'system' AND sp.isDeleted = false ORDER BY sp.createdAtUTC DESC")
    List<ServicePrincipal> findSystemScopedServicePrincipals();

    /**
     * find service principal by azure ad object id
     */
    @Query("SELECT sp FROM ServicePrincipal sp WHERE sp.objectId = :objectId AND sp.isDeleted = false")
    Optional<ServicePrincipal> findByObjectId(@Param("objectId") String objectId);
}

