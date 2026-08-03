package com.iam.repository;

import com.iam.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * qcell
 * repository for customer entity
 * provides crud operations for customer management
 */
@Repository
public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    /**
     * find customer by organization key
     */
    Optional<Customer> findByOrganizationKey(String organizationKey);

    /**
     * find all active customers
     */
    @Query("SELECT c FROM Customer c WHERE c.isActive = true AND c.isDeleted = false ORDER BY c.organizationName")
    List<Customer> findAllActive();

    /**
     * check if organization key exists
     */
    boolean existsByOrganizationKey(String organizationKey);

    /**
     * find customers by subscription tier
     */
    @Query("SELECT c FROM Customer c WHERE c.subscriptionTier = :tier AND c.isActive = true AND c.isDeleted = false")
    List<Customer> findBySubscriptionTier(@Param("tier") String tier);

    /**
     * count active customers
     */
    @Query("SELECT COUNT(c) FROM Customer c WHERE c.isActive = true AND c.isDeleted = false")
    long countActiveCustomers();
}

