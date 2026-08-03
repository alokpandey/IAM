package com.qcell.iam.security.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * qcell
 * utility class for extracting roles from JWT authentication tokens.
 * centralizes the JWT roles-extraction contract to ensure consistency across aspects.
 *
 * this prevents duplication and ensures that any future changes to role extraction
 * (e.g., supporting roles claim as a single string, falling back to different claims)
 * are applied consistently across all authorization checks.
 *
 * @since 1.0.0
 */
@Slf4j
public final class JwtRoleExtractor {

    // prevent instantiation
    private JwtRoleExtractor() {
        throw new UnsupportedOperationException("utility class cannot be instantiated");
    }

    /**
     * extracts roles from JWT authentication token.
     * roles are extracted from the 'roles' claim ONLY (not scopes).
     * scopes like 'access_as_user' are NOT roles and should not be treated as such.
     *
     * @param authentication authentication object
     * @return set of role names, or empty set if no roles found
     */
    public static Set<String> extractRoles(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            Jwt jwt = jwtAuth.getToken();

            // extract from 'roles' claim (service principal roles)
            List<String> rolesClaim = jwt.getClaimAsStringList("roles");
            if (rolesClaim != null && !rolesClaim.isEmpty()) {
                log.debug("extracted {} roles from JWT 'roles' claim", rolesClaim.size());
                return rolesClaim.stream().collect(Collectors.toSet());
            }

            log.debug("no roles found in JWT 'roles' claim");
        }

        return Set.of();
    }
}

