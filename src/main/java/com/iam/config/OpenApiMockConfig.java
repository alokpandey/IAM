package com.iam.config;

import com.iam.repository.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

import static org.mockito.Mockito.mock;

/**
 * qcell
 * mock configuration for openapi spec generation
 * provides mock beans so application can start without database
 * only used when generating openapi spec with 'openapi' profile
 *
 * note: mockito is in 'provided' scope - available at compile time but not in production jar
 */
@Configuration
@Profile("openapi")
public class OpenApiMockConfig {

    @Bean
    @Primary
    public CustomerRepository customerRepository() {
        return mock(CustomerRepository.class);
    }

    @Bean
    @Primary
    public UserRepository userRepository() {
        return mock(UserRepository.class);
    }

    @Bean
    @Primary
    public GroupRepository groupRepository() {
        return mock(GroupRepository.class);
    }

    @Bean
    @Primary
    public UserGroupRepository userGroupRepository() {
        return mock(UserGroupRepository.class);
    }

    @Bean
    @Primary
    public GroupRoleRepository groupRoleRepository() {
        return mock(GroupRoleRepository.class);
    }

    @Bean
    @Primary
    public AuditLogRepository auditLogRepository() {
        return mock(AuditLogRepository.class);
    }
}

