package com.iam.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * qcell
 * 
 * security configuration for actuator endpoints
 * allows kubernetes health probes to access readiness/liveness endpoints without authentication
 */
@Configuration
public class ActuatorSecurityConfig {

    /**
     * configure security filter chain for actuator endpoints (no authentication required).
     * this filter chain has highest priority to allow kubernetes health probes.
     *
     * @param http http security configuration
     * @return configured security filter chain for actuator endpoints
     * @throws Exception if configuration fails
     */
    @Bean(name = "actuatorSecurityFilterChain")
    @Order(0)
    public SecurityFilterChain actuatorSecurityFilterChain(HttpSecurity http) throws Exception {

        http
            // only apply to actuator endpoints
            .securityMatchers(matchers -> matchers
                .requestMatchers("/actuator/**", "/api/actuator/**"))

            // disable csrf for stateless api
            .csrf(AbstractHttpConfigurer::disable)

            // stateless session management
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // allow all requests to actuator endpoints without authentication
            .authorizeHttpRequests(auth -> auth
                .anyRequest().permitAll()
            );

        return http.build();
    }
}

