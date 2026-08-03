package com.iam.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * qcell
 * 
 * security configuration for public endpoints (development/testing only)
 * WARNING: only enabled in non-production profiles
 */
@Configuration
@Profile("!prod")
public class PublicEndpointSecurityConfig {

    /**
     * configure security filter chain for public endpoints (no authentication required).
     * this filter chain allows access to /public/** endpoints for development/testing.
     *
     * @param http http security configuration
     * @return configured security filter chain for public endpoints
     * @throws Exception if configuration fails
     */
    @Bean(name = "publicEndpointSecurityFilterChain")
    @Order(0)
    public SecurityFilterChain publicEndpointSecurityFilterChain(HttpSecurity http) throws Exception {

        http
            // only apply to public endpoints
            .securityMatchers(matchers -> matchers
                .requestMatchers("/public/**", "/api/public/**"))

            // disable csrf for stateless api
            .csrf(AbstractHttpConfigurer::disable)

            // stateless session management
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // allow all requests to public endpoints without authentication
            .authorizeHttpRequests(auth -> auth
                .anyRequest().permitAll()
            );

        return http.build();
    }
}

