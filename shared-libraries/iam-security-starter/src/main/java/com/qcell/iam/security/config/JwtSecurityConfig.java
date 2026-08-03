/**
 * qcell
 * jwt security configuration for oauth2 resource server
 */
package com.qcell.iam.security.config;

import com.qcell.iam.security.filter.CorrelationIdFilter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.util.ArrayList;
import java.util.List;

/**
 * configures jwt-based security for oauth2 resource server.
 * validates jwt tokens issued by azure ad and extracts roles/scopes.
 * 
 * @since 1.0.0
 */
@Slf4j
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class JwtSecurityConfig {

    @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}")
    private String issuerUri;

    @Value("${spring.security.oauth2.resourceserver.jwt.audiences}")
    private List<String> audiences;

    @Value("${azure.ad.tenant-id}")
    private String tenantId;

    /**
     * configures security filter chain for public auth endpoints (no JWT validation).
     * this filter chain has higher priority and matches ONLY token endpoints.
     *
     * SECURITY FIX (PR #35): /auth/check-access removed from this chain to prevent
     * unauthenticated authorization oracle. Only /auth/token and /auth/token/obo
     * remain public for service-principal bootstrap and on-behalf-of flows.
     *
     * @param http http security configuration
     * @param correlationIdFilter correlation id filter for request tracing
     * @return configured security filter chain for auth endpoints
     * @throws Exception if configuration fails
     */
    @Bean(name = "authSecurityFilterChain")
    @org.springframework.core.annotation.Order(1)
    public SecurityFilterChain authSecurityFilterChain(
            HttpSecurity http,
            CorrelationIdFilter correlationIdFilter) throws Exception {

        log.info("configuring public auth security filter chain (token endpoints only)");

        http
            // only apply to specific public auth endpoints - NOT /auth/check-access
            .securityMatchers(matchers -> matchers
                .requestMatchers(HttpMethod.POST, "/auth/token", "/api/auth/token")
                .requestMatchers(HttpMethod.POST, "/auth/token/obo", "/api/auth/token/obo"))

            // disable csrf for stateless api
            .csrf(AbstractHttpConfigurer::disable)

            // stateless session management
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // allow all requests to these specific endpoints without authentication
            .authorizeHttpRequests(auth -> auth
                .anyRequest().permitAll()
            )

            // add correlation id filter
            .addFilterBefore(correlationIdFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * configures security filter chain with jwt validation for protected endpoints.
     * this filter chain has lower priority and matches all other endpoints.
     *
     * @param http http security configuration
     * @param correlationIdFilter correlation id filter for request tracing
     * @return configured security filter chain
     * @throws Exception if configuration fails
     */
    @Bean(name = "jwtSecurityFilterChain")
    @org.springframework.core.annotation.Order(2)
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            CorrelationIdFilter correlationIdFilter) throws Exception {

        log.info("configuring jwt security filter chain");

        http
            // disable csrf for stateless api
            .csrf(AbstractHttpConfigurer::disable)

            // stateless session management
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // configure authorization
            .authorizeHttpRequests(auth -> auth
                // public endpoints
                .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                .requestMatchers("/health").permitAll()
                .requestMatchers("/api/*/health").permitAll()
                .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**", "/api-docs/**", "/api/api-docs/**", "/swagger-resources/**", "/webjars/**").permitAll()
                // allow GET /roles for CLI to fetch available roles
                .requestMatchers(HttpMethod.GET, "/roles", "/api/roles").permitAll()
                // allow POST /auth/validate for token validation (used by gateways/services)
                // NOTE: /auth/validate uses tokenValidationJwtDecoder which validates signature, issuer,
                // and expiration but NOT audience, allowing it to validate tokens for any Helios service.
                // This is intentional - APIM and other gateways need to validate tokens for multiple audiences.
                .requestMatchers(HttpMethod.POST, "/auth/validate", "/api/auth/validate").permitAll()

                // NOTE: /auth/token and /auth/token/obo are handled by authSecurityFilterChain (Order 1)
                // /auth/check-access is now AUTHENTICATED (not in public chain) to prevent authorization oracle

                // all other requests require authentication
                .anyRequest().authenticated()
            )

            // configure oauth2 resource server with jwt
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.decoder(jwtDecoder()))
            )

            // add correlation id filter before authentication
            .addFilterBefore(correlationIdFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * creates jwt decoder with custom validators.
     * validates issuer, audience, and token expiration.
     * 
     * @return configured jwt decoder
     */
    @Bean
    public JwtDecoder jwtDecoder() {
        // support both ciam and standard azure ad issuers
        String ciamIssuer = issuerUri;
        String standardIssuer = "https://login.microsoftonline.com/" + tenantId + "/v2.0";

        log.info("configuring multi-issuer jwt decoder");
        log.info("  ciam issuer: {}", ciamIssuer);
        log.info("  standard issuer: {}", standardIssuer);

        // create decoders with explicit jwks uris
        // remove /v2.0 from issuer before appending /discovery/v2.0/keys
        String ciamJwksUri = ciamIssuer.replace("/v2.0", "") + "/discovery/v2.0/keys";
        String standardJwksUri = standardIssuer.replace("/v2.0", "") + "/discovery/v2.0/keys";

        NimbusJwtDecoder ciamDecoder = NimbusJwtDecoder.withJwkSetUri(ciamJwksUri).build();
        NimbusJwtDecoder standardDecoder = NimbusJwtDecoder.withJwkSetUri(standardJwksUri).build();

        // configure validators for ciam decoder
        ciamDecoder.setJwtValidator(createValidator(ciamIssuer));

        // configure validators for standard decoder
        standardDecoder.setJwtValidator(createValidator(standardIssuer));

        // return delegating decoder that tries both
        return token -> {
            try {
                return ciamDecoder.decode(token);
            } catch (JwtException e) {
                log.debug("failed to decode with ciam issuer, trying standard issuer");
                // try standard issuer
                return standardDecoder.decode(token);
            }
        };
    }

    /**
     * creates jwt decoder for token validation endpoint that validates any token.
     * validates signature, issuer, and expiration but NOT audience.
     * this allows the /api/auth/validate endpoint to validate tokens for any service.
     *
     * @return configured jwt decoder without audience validation
     */
    @Bean(name = "tokenValidationJwtDecoder")
    public JwtDecoder tokenValidationJwtDecoder() {
        // support both ciam and standard azure ad issuers
        String ciamIssuer = issuerUri;
        String standardIssuer = "https://login.microsoftonline.com/" + tenantId + "/v2.0";

        log.info("configuring token validation jwt decoder (no audience validation)");

        // create decoders with explicit jwks uris
        String ciamJwksUri = ciamIssuer.replace("/v2.0", "") + "/discovery/v2.0/keys";
        String standardJwksUri = standardIssuer.replace("/v2.0", "") + "/discovery/v2.0/keys";

        NimbusJwtDecoder ciamDecoder = NimbusJwtDecoder.withJwkSetUri(ciamJwksUri).build();
        NimbusJwtDecoder standardDecoder = NimbusJwtDecoder.withJwkSetUri(standardJwksUri).build();

        // configure validators WITHOUT audience validation
        ciamDecoder.setJwtValidator(createValidatorWithoutAudience(ciamIssuer));
        standardDecoder.setJwtValidator(createValidatorWithoutAudience(standardIssuer));

        // return delegating decoder that tries both
        return token -> {
            try {
                return ciamDecoder.decode(token);
            } catch (JwtException e) {
                log.debug("failed to decode with ciam issuer, trying standard issuer");
                // try standard issuer
                return standardDecoder.decode(token);
            }
        };
    }

    private OAuth2TokenValidator<Jwt> createValidator(String issuer) {
        List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
        validators.add(new JwtTimestampValidator());
        validators.add(new JwtIssuerValidator(issuer));

        // add audience validator if configured
        if (audiences != null && !audiences.isEmpty()) {
            validators.add(new JwtClaimValidator<List<String>>("aud",
                aud -> aud != null && audiences.stream().anyMatch(aud::contains)));
        }

        return new DelegatingOAuth2TokenValidator<>(validators);
    }

    private OAuth2TokenValidator<Jwt> createValidatorWithoutAudience(String issuer) {
        List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
        validators.add(new JwtTimestampValidator());
        validators.add(new JwtIssuerValidator(issuer));
        // no audience validation
        return new DelegatingOAuth2TokenValidator<>(validators);
    }

    /**
     * creates correlation id filter for distributed tracing.
     *
     * @return correlation id filter
     */
    @Bean
    public CorrelationIdFilter correlationIdFilter() {
        return new CorrelationIdFilter();
    }
}

