package com.iam.config;

import com.iam.entity.Customer;
import com.iam.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * qcell
 * seeds initial data into the database on application startup
 * only runs if database is empty
 */
@Component
@RequiredArgsConstructor
@Slf4j
@Profile("!integration & !openapi & !test & !fabric-test")
public class DataSeeder implements ApplicationRunner {

    private final CustomerRepository customerRepository;

    @Override
    public void run(ApplicationArguments args) {
        log.info("Checking if initial data seeding is required...");

        // only seed if no customers exist
        if (customerRepository.count() == 0) {
            log.info("Database is empty. Seeding initial customer data...");
            seedCustomers();
        } else {
            log.info("Database already contains data. Skipping seeding.");
        }
    }

    private void seedCustomers() {
        // create demo customer
        Customer demoCustomer = Customer.builder()
                .organizationKey("DEMO001")
                .organizationName("Demo Customer")
                .subscriptionTier("STANDARD")
                .maxUsers(50)
                .isActive(true)
                .isDeleted(false)
                .createdBy("SYSTEM")
                .updatedBy("SYSTEM")
                .createdAtUTC(LocalDateTime.now())
                .updatedAtUTC(LocalDateTime.now())
                .build();

        customerRepository.save(demoCustomer);
        log.info("Created demo customer: {} (ID: {})", demoCustomer.getOrganizationName(), demoCustomer.getTenantId());

        // create test customer
        Customer testCustomer = Customer.builder()
                .organizationKey("TEST001")
                .organizationName("Test Customer")
                .subscriptionTier("BASIC")
                .maxUsers(10)
                .isActive(true)
                .isDeleted(false)
                .createdBy("SYSTEM")
                .updatedBy("SYSTEM")
                .createdAtUTC(LocalDateTime.now())
                .updatedAtUTC(LocalDateTime.now())
                .build();

        customerRepository.save(testCustomer);
        log.info("Created test customer: {} (ID: {})", testCustomer.getOrganizationName(), testCustomer.getTenantId());

        log.info("Initial data seeding completed successfully.");
    }
}

