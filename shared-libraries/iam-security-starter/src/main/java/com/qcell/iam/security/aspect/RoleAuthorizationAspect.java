/**
 * qcell
 * aspect for enforcing role-based authorization
 */
package com.qcell.iam.security.aspect;

import com.qcell.iam.security.annotation.RequirePermission;
import com.qcell.iam.security.annotation.RequireRole;
import com.qcell.iam.security.util.JwtRoleExtractor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * aspect that intercepts methods annotated with @RequireRole.
 * validates that authenticated user has required roles from jwt token.
 *
 * @since 1.0.0
 */
@Slf4j
@Aspect
@Component
@Order(1)  // Run BEFORE PermissionCheckAspect (Order 2) to allow role-based auth to succeed first
public class RoleAuthorizationAspect {

    /**
     * intercepts method calls annotated with @RequireRole.
     * validates user has required roles before allowing method execution.
     *
     * CRITICAL SECURITY FIX: This aspect now enforces role-based authorization strictly.
     * - If method has BOTH @RequireRole AND @RequirePermission: role check passes → grant access, fails → try permission check
     * - If method has ONLY @RequireRole: role check MUST pass or AccessDeniedException is thrown
     * - Empty roles in token → AccessDeniedException (no silent bypass)
     *
     * @param joinPoint method join point
     * @param requireRole annotation with required roles
     * @throws AccessDeniedException if role check fails and no @RequirePermission exists
     */
    @Before("@annotation(requireRole)")
    public void checkRoles(JoinPoint joinPoint, RequireRole requireRole) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        String methodName = method.getName();

        log.debug("checking role authorization for method: {}", methodName);

        // get authentication from security context
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            log.warn("no authenticated user found for method: {}", methodName);
            throw new AccessDeniedException("authentication required");
        }

        // extract roles from jwt token using centralized utility
        Set<String> userRoles = JwtRoleExtractor.extractRoles(authentication);
        log.debug("token roles: {}", userRoles);

        // get required roles from annotation
        List<String> requiredRoles = Arrays.asList(requireRole.value());
        log.debug("required roles: {}", requiredRoles);

        // check if token has required roles
        boolean hasAccess = !userRoles.isEmpty() && (requireRole.requireAll()
            ? userRoles.containsAll(requiredRoles)  // AND logic
            : requiredRoles.stream().anyMatch(userRoles::contains));  // OR logic

        if (hasAccess) {
            log.debug("access granted via role check for method: {}", methodName);
            return;
        }

        // role check failed - check if method also has @RequirePermission for fallback
        // if method has dual authorization, allow fallback to permission check
        // if method has ONLY @RequireRole, deny access immediately
        boolean hasPermissionAnnotation = method.isAnnotationPresent(RequirePermission.class);

        if (hasPermissionAnnotation) {
            // dual authorization: allow fallback to @RequirePermission aspect
            log.debug("role check failed - roles: {}, required: {} - allowing fallback to permission-based authorization",
                userRoles, requiredRoles);
            return;
        }

        // ONLY @RequireRole present - MUST deny access
        log.warn("access denied for method {}: insufficient roles. required={}, actual={}",
            methodName, requiredRoles, userRoles);
        throw new AccessDeniedException("insufficient permissions: required roles " + requiredRoles);
    }

}

