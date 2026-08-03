package com.iam.service;

import com.iam.entity.Customer;
import com.iam.exception.ResourceNotFoundException;
import com.iam.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * qcell
 * service for customer management operations
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CustomerService {

    private final CustomerRepository customerRepository;

    /**
     * create a new customer
     */
    @Transactional
    public Customer createCustomer(Customer customer) {
        log.info("Creating customer: {}", customer.getOrganizationName());

        // check if organization key already exists
        if (customerRepository.existsByOrganizationKey(customer.getOrganizationKey())) {
            throw new RuntimeException("Organization key already exists: " + customer.getOrganizationKey());
        }

        // set audit fields
        LocalDateTime now = LocalDateTime.now();
        customer.setCreatedAtUTC(now);
        customer.setUpdatedAtUTC(now);
        customer.setCreatedBy("SYSTEM"); // todo: extract from security context when available
        customer.setUpdatedBy("SYSTEM");

        return customerRepository.save(customer);
    }

    /**
     * get customer by id
     */
    @Transactional(readOnly = true)
    public Customer getCustomerById(UUID tenantId) {
        log.info("Getting customer by id: {}", tenantId);
        return customerRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + tenantId));
    }

    /**
     * get customer by organization key
     */
    @Transactional(readOnly = true)
    public Customer getCustomerByCode(String organizationKey) {
        log.info("Getting customer by organization key: {}", organizationKey);
        return customerRepository.findByOrganizationKey(organizationKey)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + organizationKey));
    }

    /**
     * get all active customers
     */
    @Transactional(readOnly = true)
    public List<Customer> getAllActiveCustomers() {
        log.info("Getting all active customers");
        return customerRepository.findAllActive();
    }

    /**
     * update customer
     */
    @Transactional
    public Customer updateCustomer(UUID tenantId, Customer updates) {
        log.info("Updating customer: {}", tenantId);

        Customer customer = getCustomerById(tenantId);

        if (updates.getOrganizationName() != null) {
            customer.setOrganizationName(updates.getOrganizationName());
        }
        if (updates.getSubscriptionTier() != null) {
            customer.setSubscriptionTier(updates.getSubscriptionTier());
        }
        if (updates.getMaxUsers() != null) {
            customer.setMaxUsers(updates.getMaxUsers());
        }
        if (updates.getIsActive() != null) {
            customer.setIsActive(updates.getIsActive());
        }

        // set audit fields
        customer.setUpdatedAtUTC(LocalDateTime.now());
        customer.setUpdatedBy("SYSTEM"); // todo: extract from security context when available

        return customerRepository.save(customer);
    }

    /**
     * deactivate customer
     */
    @Transactional
    public void deactivateCustomer(UUID tenantId) {
        log.info("Deactivating customer: {}", tenantId);

        Customer customer = getCustomerById(tenantId);
        customer.setIsActive(false);
        customer.setUpdatedAtUTC(LocalDateTime.now());

        customerRepository.save(customer);
    }
}

