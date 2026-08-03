package com.iam.integration.rbac;

import com.iam.service.SecurityContextService;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * qcell
 * test configuration for rbac integration tests
 * provides mock security context service to bypass jwt authentication
 */
@TestConfiguration
public class TestSecurityConfig {

    @Bean
    @Primary
    public SecurityContextService securityContextService() {
        SecurityContextService mock = mock(SecurityContextService.class);
        
        // return null for tenant id - tests will provide it explicitly
        when(mock.getCustomerId()).thenReturn(null);
        
        // return test user email
        when(mock.getUserEmail()).thenReturn("integration-test@test.com");
        
        // not a service principal
        when(mock.isServicePrincipal()).thenReturn(false);
        
        return mock;
    }
}

