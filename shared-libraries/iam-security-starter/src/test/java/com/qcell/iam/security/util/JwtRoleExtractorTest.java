package com.qcell.iam.security.util;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * qcell
 * tests for JwtRoleExtractor utility class.
 * ensures consistent JWT role extraction across authorization aspects.
 *
 * @since 1.0.0
 */
class JwtRoleExtractorTest {

    @Test
    void extractRoles_shouldReturnEmptySet_whenAuthenticationIsNull() {
        Set<String> roles = JwtRoleExtractor.extractRoles(null);
        assertThat(roles).isEmpty();
    }

    @Test
    void extractRoles_shouldReturnEmptySet_whenAuthenticationIsNotJwt() {
        // Use a non-JWT authentication implementation
        Authentication auth = new TestingAuthenticationToken("test-user", "password");
        Set<String> roles = JwtRoleExtractor.extractRoles(auth);
        assertThat(roles).isEmpty();
    }

    @Test
    void extractRoles_shouldReturnEmptySet_whenNoRolesClaimPresent() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "test-user");
        claims.put("oid", "user-object-id");

        Jwt jwt = createJwt(claims);
        JwtAuthenticationToken auth = new JwtAuthenticationToken(jwt, Collections.emptyList());

        Set<String> roles = JwtRoleExtractor.extractRoles(auth);
        assertThat(roles).isEmpty();
    }

    @Test
    void extractRoles_shouldReturnEmptySet_whenRolesClaimIsEmpty() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "test-user");
        claims.put("roles", Collections.emptyList());

        Jwt jwt = createJwt(claims);
        JwtAuthenticationToken auth = new JwtAuthenticationToken(jwt, Collections.emptyList());

        Set<String> roles = JwtRoleExtractor.extractRoles(auth);
        assertThat(roles).isEmpty();
    }

    @Test
    void extractRoles_shouldExtractRolesFromRolesClaim() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "test-user");
        claims.put("roles", List.of("user.admin", "user.write", "user.read"));

        Jwt jwt = createJwt(claims);
        JwtAuthenticationToken auth = new JwtAuthenticationToken(jwt, Collections.emptyList());

        Set<String> roles = JwtRoleExtractor.extractRoles(auth);
        assertThat(roles).containsExactlyInAnyOrder("user.admin", "user.write", "user.read");
    }

    @Test
    void extractRoles_shouldNotExtractFromScopeClaim() {
        // scopes are NOT roles - this test ensures scopes are ignored
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "test-user");
        claims.put("scp", "user.read user.write");  // scopes should be ignored

        Jwt jwt = createJwt(claims);
        List<GrantedAuthority> authorities = List.of(
            new SimpleGrantedAuthority("SCOPE_user.read"),
            new SimpleGrantedAuthority("SCOPE_user.write")
        );
        JwtAuthenticationToken auth = new JwtAuthenticationToken(jwt, authorities);

        Set<String> roles = JwtRoleExtractor.extractRoles(auth);
        assertThat(roles).isEmpty();  // scopes should NOT be extracted as roles
    }

    @Test
    void extractRoles_shouldOnlyExtractFromRolesClaimNotScopes() {
        // verify that when both roles and scopes are present, only roles are extracted
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "test-user");
        claims.put("roles", List.of("user.admin", "user.write"));
        claims.put("scp", "access_as_user");

        Jwt jwt = createJwt(claims);
        List<GrantedAuthority> authorities = List.of(
            new SimpleGrantedAuthority("SCOPE_access_as_user")
        );
        JwtAuthenticationToken auth = new JwtAuthenticationToken(jwt, authorities);

        Set<String> roles = JwtRoleExtractor.extractRoles(auth);
        assertThat(roles).containsExactlyInAnyOrder("user.admin", "user.write");
        assertThat(roles).doesNotContain("access_as_user");
    }

    @Test
    void extractRoles_shouldReturnSetWithNoDuplicates() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "test-user");
        // JWT spec shouldn't allow duplicates, but test defensive coding
        claims.put("roles", List.of("user.admin", "user.write", "user.admin"));

        Jwt jwt = createJwt(claims);
        JwtAuthenticationToken auth = new JwtAuthenticationToken(jwt, Collections.emptyList());

        Set<String> roles = JwtRoleExtractor.extractRoles(auth);
        assertThat(roles).containsExactlyInAnyOrder("user.admin", "user.write");
    }

    // helper method
    private Jwt createJwt(Map<String, Object> claims) {
        return new Jwt(
            "test-token-value",
            Instant.now(),
            Instant.now().plusSeconds(3600),
            Map.of("alg", "RS256"),
            claims
        );
    }
}

