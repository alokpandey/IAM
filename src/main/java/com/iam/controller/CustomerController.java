package com.iam.controller;

import com.iam.entity.Customer;
import com.iam.service.CustomerService;
import com.iam.service.SecurityContextService;
import com.qcell.iam.security.annotation.RequireRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * qcell
 * rest controller for customer management operations
 */
@RestController
@RequestMapping("/customers")
@RequiredArgsConstructor
@Slf4j
public class CustomerController {

    private final CustomerService customerService;
    private final SecurityContextService securityContextService;

    /**
     * resolve tenant id from provided parameter or jwt token
     * SECURITY: Validates caller-supplied tenantId against JWT claim for user tokens
     */
    private UUID resolveTenantId(UUID providedTenantId) {
        UUID jwtTenantId = securityContextService.getCustomerId();

        if (providedTenantId == null) {
            if (jwtTenantId == null) {
                throw new IllegalArgumentException("tenantId is required (not available in token)");
            }
            return jwtTenantId;
        }

        if (jwtTenantId != null && !jwtTenantId.equals(providedTenantId)) {
            log.error("Tenant ID mismatch - JWT: {}, Provided: {}", jwtTenantId, providedTenantId);
            throw new SecurityException("tenantId parameter does not match authenticated user's tenant");
        }

        return providedTenantId;
    }

    /**
     * create a new customer
     */
    @PostMapping
    @RequireRole("customer.admin")
    public ResponseEntity<Customer> createCustomer(@RequestBody Customer customer) {
        log.info("Creating customer: {}", customer.getOrganizationName());
        Customer created = customerService.createCustomer(customer);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * get customer by id
     */
    @GetMapping("/{tenantId}")
    @RequireRole({"customer.read", "customer.admin"})
    public ResponseEntity<Customer> getCustomer(@PathVariable UUID tenantId) {
        log.info("Getting customer: {}", tenantId);
        UUID effectiveTenantId = resolveTenantId(tenantId);
        Customer customer = customerService.getCustomerById(effectiveTenantId);
        return ResponseEntity.ok(customer);
    }

    /**
     * get customer by organization key
     */
    @GetMapping("/code/{organizationKey}")
    @RequireRole({"customer.read", "customer.admin"})
    public ResponseEntity<Customer> getCustomerByCode(@PathVariable String organizationKey) {
        log.info("Getting customer by organization key: {}", organizationKey);
        Customer customer = customerService.getCustomerByCode(organizationKey);
        return ResponseEntity.ok(customer);
    }

    /**
     * get all active customers
     */
    @GetMapping
    @RequireRole({"customer.read", "customer.admin"})
    public ResponseEntity<List<Customer>> getAllCustomers() {
        log.info("Getting all active customers");
        List<Customer> customers = customerService.getAllActiveCustomers();
        return ResponseEntity.ok(customers);
    }

    /**
     * update customer
     */
    @PutMapping("/{tenantId}")
    @RequireRole("customer.admin")
    public ResponseEntity<Customer> updateCustomer(
            @PathVariable UUID tenantId,
            @RequestBody Customer customer) {
        log.info("Updating customer: {}", tenantId);
        UUID effectiveTenantId = resolveTenantId(tenantId);
        Customer updated = customerService.updateCustomer(effectiveTenantId, customer);
        return ResponseEntity.ok(updated);
    }

    /**
     * deactivate customer
     */
    @DeleteMapping("/{tenantId}")
    @RequireRole("customer.admin")
    public ResponseEntity<Void> deactivateCustomer(@PathVariable UUID tenantId) {
        log.info("Deactivating customer: {}", tenantId);
        UUID effectiveTenantId = resolveTenantId(tenantId);
        customerService.deactivateCustomer(effectiveTenantId);
        return ResponseEntity.noContent().build();
    }
}

