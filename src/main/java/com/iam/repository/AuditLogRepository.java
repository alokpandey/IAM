package com.iam.repository;

import com.iam.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * qcell
 * repository for audit log entity with tenant isolation
 * all queries must filter by tenant_id for compliance
 */
@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    /**
     * find audit logs for a tenant (tenant isolation)
     */
    @Query("SELECT a FROM AuditLog a WHERE a.tenantId = :tenantId AND a.isDeleted = false ORDER BY a.createdAtUTC DESC")
    Page<AuditLog> findByCustomerId(@Param("tenantId") UUID tenantId, Pageable pageable);

    /**
     * find audit logs for a user within a tenant (tenant isolation)
     */
    @Query("SELECT a FROM AuditLog a WHERE a.tenantId = :tenantId AND a.actorUserId = :userId AND a.isDeleted = false ORDER BY a.createdAtUTC DESC")
    Page<AuditLog> findByCustomerIdAndUserId(@Param("tenantId") UUID tenantId,
                                               @Param("userId") UUID userId,
                                               Pageable pageable);

    /**
     * find audit logs by event type for a tenant (tenant isolation)
     */
    @Query("SELECT a FROM AuditLog a WHERE a.tenantId = :tenantId AND a.eventType = :eventType AND a.isDeleted = false ORDER BY a.createdAtUTC DESC")
    Page<AuditLog> findByCustomerIdAndAction(@Param("tenantId") UUID tenantId,
                                               @Param("eventType") String eventType,
                                               Pageable pageable);

    /**
     * find audit logs by resource type for a tenant (tenant isolation)
     */
    @Query("SELECT a FROM AuditLog a WHERE a.tenantId = :tenantId AND a.targetResourceType = :resourceType AND a.isDeleted = false ORDER BY a.createdAtUTC DESC")
    Page<AuditLog> findByCustomerIdAndEntityType(@Param("tenantId") UUID tenantId,
                                                   @Param("resourceType") String resourceType,
                                                   Pageable pageable);

    /**
     * find audit logs by date range for a tenant (tenant isolation)
     */
    @Query("SELECT a FROM AuditLog a WHERE a.tenantId = :tenantId AND " +
           "a.createdAtUTC BETWEEN :startDate AND :endDate AND a.isDeleted = false ORDER BY a.createdAtUTC DESC")
    Page<AuditLog> findByCustomerIdAndDateRange(@Param("tenantId") UUID tenantId,
                                                  @Param("startDate") LocalDateTime startDate,
                                                  @Param("endDate") LocalDateTime endDate,
                                                  Pageable pageable);

    /**
     * find audit logs by correlation id for distributed tracing
     */
    @Query("SELECT a FROM AuditLog a WHERE a.correlationId = :correlationId AND a.isDeleted = false ORDER BY a.createdAtUTC")
    List<AuditLog> findByCorrelationId(@Param("correlationId") String correlationId);

    /**
     * find failed operations for a tenant (tenant isolation)
     */
    @Query("SELECT a FROM AuditLog a WHERE a.tenantId = :tenantId AND a.resultStatus = 'FAILURE' AND a.isDeleted = false ORDER BY a.createdAtUTC DESC")
    Page<AuditLog> findFailedByCustomerId(@Param("tenantId") UUID tenantId, Pageable pageable);

    /**
     * count audit logs for a tenant (tenant isolation)
     */
    @Query("SELECT COUNT(a) FROM AuditLog a WHERE a.tenantId = :tenantId AND a.isDeleted = false")
    long countByCustomerId(@Param("tenantId") UUID tenantId);

    /**
     * count failed operations for a tenant (tenant isolation)
     */
    @Query("SELECT COUNT(a) FROM AuditLog a WHERE a.tenantId = :tenantId AND a.resultStatus = 'FAILURE' AND a.isDeleted = false")
    long countFailedByCustomerId(@Param("tenantId") UUID tenantId);
}

