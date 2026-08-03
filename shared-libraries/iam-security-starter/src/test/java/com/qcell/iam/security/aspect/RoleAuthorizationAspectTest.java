/**
 * qcell
 * unit tests for role authorization aspect
 */
package com.qcell.iam.security.aspect;

import com.qcell.iam.security.annotation.RequireRole;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * tests role authorization aspect functionality.
 *
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
class RoleAuthorizationAspectTest {

    private RoleAuthorizationAspect aspect;

    @Mock
    private JoinPoint joinPoint;

    @Mock
    private MethodSignature methodSignature;

    @BeforeEach
    void setUp() {
        aspect = new RoleAuthorizationAspect();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void testAllowsAccessWithRequiredRole() throws NoSuchMethodException {
        // given
        RequireRole annotation = createRequireRoleAnnotation(new String[]{"user.write"}, false);
        Authentication auth = createAuthenticationWithRoles("user.write", "user.read");
        setAuthentication(auth);

        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(methodSignature.getMethod()).thenReturn(getTestMethod());

        // when/then - should not throw exception
        assertDoesNotThrow(() -> aspect.checkRoles(joinPoint, annotation));
    }

    @Test
    void testDeniesAccessWithoutRequiredRole() throws NoSuchMethodException {
        // given
        RequireRole annotation = createRequireRoleAnnotation(new String[]{"user.admin"}, false);
        Authentication auth = createAuthenticationWithRoles("user.read");
        setAuthentication(auth);

        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(methodSignature.getMethod()).thenReturn(getTestMethod());

        // when/then
        AccessDeniedException exception = assertThrows(
            AccessDeniedException.class,
            () -> aspect.checkRoles(joinPoint, annotation)
        );

        assertTrue(exception.getMessage().contains("insufficient permissions"));
    }

    @Test
    void testAllowsAccessWithAnyRequiredRole() throws NoSuchMethodException {
        // given - user has user.write, needs user.admin OR user.write
        RequireRole annotation = createRequireRoleAnnotation(
            new String[]{"user.admin", "user.write"}, false);
        Authentication auth = createAuthenticationWithRoles("user.write");
        setAuthentication(auth);

        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(methodSignature.getMethod()).thenReturn(getTestMethod());

        // when/then - should not throw exception
        assertDoesNotThrow(() -> aspect.checkRoles(joinPoint, annotation));
    }

    @Test
    void testRequiresAllRolesWhenRequireAllIsTrue() throws NoSuchMethodException {
        // given - user has only user.write, needs both user.admin AND user.write
        RequireRole annotation = createRequireRoleAnnotation(
            new String[]{"user.admin", "user.write"}, true);
        Authentication auth = createAuthenticationWithRoles("user.write");
        setAuthentication(auth);

        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(methodSignature.getMethod()).thenReturn(getTestMethod());

        // when/then
        assertThrows(
            AccessDeniedException.class,
            () -> aspect.checkRoles(joinPoint, annotation)
        );
    }

    @Test
    void testAllowsAccessWhenUserHasAllRequiredRoles() throws NoSuchMethodException {
        // given - user has both roles
        RequireRole annotation = createRequireRoleAnnotation(
            new String[]{"user.admin", "user.write"}, true);
        Authentication auth = createAuthenticationWithRoles("user.admin", "user.write");
        setAuthentication(auth);

        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(methodSignature.getMethod()).thenReturn(getTestMethod());

        // when/then - should not throw exception
        assertDoesNotThrow(() -> aspect.checkRoles(joinPoint, annotation));
    }

    @Test
    void testDeniesAccessWhenNotAuthenticated() throws NoSuchMethodException {
        // given
        RequireRole annotation = createRequireRoleAnnotation(new String[]{"user.write"}, false);
        // no authentication set

        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(methodSignature.getMethod()).thenReturn(getTestMethod());

        // when/then
        AccessDeniedException exception = assertThrows(
            AccessDeniedException.class,
            () -> aspect.checkRoles(joinPoint, annotation)
        );

        assertEquals("authentication required", exception.getMessage());
    }

    @Test
    void testExtractsRolesFromJwtToken() throws NoSuchMethodException {
        // given - jwt token with roles claim
        Map<String, Object> claims = new HashMap<>();
        claims.put("roles", List.of("user.admin", "user.write"));
        claims.put("scp", "user.read user.delete");

        Jwt jwt = createJwt(claims);
        JwtAuthenticationToken auth = new JwtAuthenticationToken(
            jwt,
            List.of(new SimpleGrantedAuthority("SCOPE_default"))
        );
        setAuthentication(auth);

        RequireRole annotation = createRequireRoleAnnotation(new String[]{"user.admin"}, false);

        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(methodSignature.getMethod()).thenReturn(getTestMethod());

        // when/then - should not throw exception
        assertDoesNotThrow(() -> aspect.checkRoles(joinPoint, annotation));
    }

    @Test
    void testDeniesAccessWhenNoRolesInToken() throws NoSuchMethodException {
        // given - authenticated user with NO roles in JWT (regular user, not service principal)
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "regular-user@company.com");
        claims.put("oid", "user-object-id");
        // NO roles claim, NO scp claim

        Jwt jwt = createJwt(claims);
        JwtAuthenticationToken auth = new JwtAuthenticationToken(
            jwt,
            Collections.emptyList()  // empty authorities
        );
        setAuthentication(auth);

        RequireRole annotation = createRequireRoleAnnotation(new String[]{"user.write"}, false);

        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(methodSignature.getMethod()).thenReturn(getTestMethod());

        // SECURITY FIX: when method has ONLY @RequireRole and token has no roles,
        // access should be DENIED (not silently allowed - that was the fail-open vulnerability)
        assertThrows(AccessDeniedException.class, () -> aspect.checkRoles(joinPoint, annotation));
    }

    @Test
    void testDeniesAccessWhenEmptyRolesInToken() throws NoSuchMethodException {
        // given - authenticated user with empty roles list
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "regular-user@company.com");
        claims.put("roles", Collections.emptyList());  // empty roles claim

        Jwt jwt = createJwt(claims);
        JwtAuthenticationToken auth = new JwtAuthenticationToken(
            jwt,
            Collections.emptyList()
        );
        setAuthentication(auth);

        RequireRole annotation = createRequireRoleAnnotation(new String[]{"user.write"}, false);

        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(methodSignature.getMethod()).thenReturn(getTestMethod());

        // SECURITY FIX: when method has ONLY @RequireRole and token has empty roles,
        // access should be DENIED (not silently allowed - that was the fail-open vulnerability)
        assertThrows(AccessDeniedException.class, () -> aspect.checkRoles(joinPoint, annotation));
    }

    // helper methods

    private void setAuthentication(Authentication auth) {
        SecurityContextImpl context = new SecurityContextImpl();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
    }

    private RequireRole createRequireRoleAnnotation(String[] roles, boolean requireAll) {
        return new RequireRole() {
            @Override
            public String[] value() {
                return roles;
            }

            @Override
            public boolean requireAll() {
                return requireAll;
            }

            @Override
            public Class<RequireRole> annotationType() {
                return RequireRole.class;
            }
        };
    }

    private Authentication createAuthenticationWithRoles(String... roles) {
        List<GrantedAuthority> authorities = Arrays.stream(roles)
            .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
            .map(GrantedAuthority.class::cast)
            .toList();

        // create jwt with minimal required claims
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "test-user");
        // SECURITY FIX: put roles in JWT claims where the aspect actually looks for them
        claims.put("roles", Arrays.asList(roles));

        return new JwtAuthenticationToken(
            createJwt(claims),
            authorities
        );
    }

    private Jwt createJwt(Map<String, Object> claims) {
        Map<String, Object> headers = new HashMap<>();
        headers.put("alg", "RS256");

        // ensure claims is not empty
        if (claims.isEmpty()) {
            claims = new HashMap<>();
            claims.put("sub", "test-user");
        }

        return new Jwt(
            "token",
            Instant.now(),
            Instant.now().plusSeconds(3600),
            headers,
            claims
        );
    }

    private Method getTestMethod() throws NoSuchMethodException {
        return this.getClass().getDeclaredMethod("testMethod");
    }

    @SuppressWarnings("unused")
    private void testMethod() {
        // test method for reflection
    }
}

