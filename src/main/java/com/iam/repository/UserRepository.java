package com.iam.repository;

import com.iam.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * qcell
 * repository for user entity with tenant isolation
 * all queries must filter by tenant_id to enforce multi-tenancy
 */
@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    /**
     * find user by id and tenant id (tenant isolation)
     */
    @Query("SELECT u FROM User u WHERE u.userId = :userId AND u.tenantId = :tenantId AND u.isDeleted = false")
    Optional<User> findByIdAndCustomerId(@Param("userId") UUID userId, @Param("tenantId") UUID tenantId);

    /**
     * find user by email and tenant id (tenant isolation)
     */
    @Query("SELECT u FROM User u WHERE u.email = :email AND u.tenantId = :tenantId AND u.isDeleted = false")
    Optional<User> findByEmailAndCustomerId(@Param("email") String email, @Param("tenantId") UUID tenantId);

    /**
     * find user by identity provider object id
     */
    Optional<User> findByIdentityProviderObjectId(UUID identityProviderObjectId);

    /**
     * find all users for a tenant (tenant isolation)
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.isDeleted = false ORDER BY u.displayName")
    List<User> findAllByCustomerId(@Param("tenantId") UUID tenantId);

    /**
     * find active users for a tenant (tenant isolation)
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.accountEnabled = true AND u.isDeleted = false ORDER BY u.displayName")
    List<User> findActiveByCustomerId(@Param("tenantId") UUID tenantId);

    /**
     * find users by sync status and tenant id (tenant isolation)
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.identityProviderSyncStatus = :syncStatus AND u.isDeleted = false")
    List<User> findBySyncStatusAndCustomerId(@Param("syncStatus") String syncStatus, @Param("tenantId") UUID tenantId);

    /**
     * find failed sync users for retry
     */
    @Query("SELECT u FROM User u WHERE u.identityProviderSyncStatus = 'FAILED' AND u.isDeleted = false ORDER BY u.updatedAtUTC")
    List<User> findFailedSyncUsers();

    /**
     * count users for a tenant (tenant isolation)
     */
    @Query("SELECT COUNT(u) FROM User u WHERE u.tenantId = :tenantId AND u.isDeleted = false")
    long countByCustomerId(@Param("tenantId") UUID tenantId);

    /**
     * count active users for a tenant (tenant isolation)
     */
    @Query("SELECT COUNT(u) FROM User u WHERE u.tenantId = :tenantId AND u.accountEnabled = true AND u.isDeleted = false")
    long countActiveByCustomerId(@Param("tenantId") UUID tenantId);

    /**
     * check if email exists for tenant (tenant isolation)
     */
    @Query("SELECT CASE WHEN COUNT(u) > 0 THEN true ELSE false END FROM User u WHERE u.email = :email AND u.tenantId = :tenantId AND u.isDeleted = false")
    boolean existsByEmailAndCustomerId(@Param("email") String email, @Param("tenantId") UUID tenantId);

    /**
     * search users by name or email for a tenant (tenant isolation)
     */
    @Query("SELECT u FROM User u WHERE u.tenantId = :tenantId AND u.isDeleted = false AND " +
           "(LOWER(u.displayName) LIKE LOWER(CONCAT('%', :searchTerm, '%')) OR " +
           "LOWER(u.email) LIKE LOWER(CONCAT('%', :searchTerm, '%'))) " +
           "ORDER BY u.displayName")
    List<User> searchByCustomerId(@Param("searchTerm") String searchTerm, @Param("tenantId") UUID tenantId);

    /**
     * find multiple users by their IDs in a single query (batch fetch to avoid N+1)
     */
    @Query("SELECT u FROM User u WHERE u.userId IN :userIds AND u.isDeleted = false")
    List<User> findAllByIdIn(@Param("userIds") List<UUID> userIds);
}

