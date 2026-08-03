package com.qcell.iam.security.aspect;

import com.qcell.iam.security.annotation.RequirePermission;
import com.qcell.iam.security.annotation.RequireRole;
import com.qcell.iam.security.service.PermissionService;
import com.qcell.iam.security.util.JwtRoleExtractor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.PathVariable;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * qcell
 * aspect to enforce permission-based access control
 * loads permissions from database via PermissionService
 * validates that authenticated user has required permissions before method execution
 */
@Aspect
@Component
@Slf4j
@Order(2)  // Run AFTER RoleAuthorizationAspect (Order 1) as fallback when role check doesn't grant access
public class PermissionCheckAspect {

    @Autowired(required = false)
    private PermissionService permissionService;

    @Before("@annotation(com.qcell.iam.security.annotation.RequirePermission)")
    public void checkPermission(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        RequirePermission annotation = method.getAnnotation(RequirePermission.class);

        if (annotation == null) {
            return;
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("user not authenticated");
        }

        // DUAL AUTHORIZATION: if method also has @RequireRole, check if role requirement is satisfied
        // if role check passes, skip permission check (OR logic: roles OR permissions)
        RequireRole roleAnnotation = method.getAnnotation(RequireRole.class);
        if (roleAnnotation != null && hasRequiredRoles(authentication, roleAnnotation)) {
            log.debug("access granted via @RequireRole - skipping permission check");
            return;
        }

        String[] requiredPermissions = annotation.value();
        boolean allowSelf = annotation.allowSelf();

        // if allowSelf is true, check if user is accessing their own data first
        if (allowSelf && isSelfAccess(joinPoint, authentication)) {
            log.debug("self-access allowed");
            return;
        }

        // SECURITY: fail closed if PermissionService is not available
        // prevents auth bypass when role check is skipped (empty roles) but permissions can't be checked
        if (permissionService == null) {
            log.error("PermissionService not available - denying access to protect endpoint. " +
                    "Ensure PermissionService bean is properly configured.");
            throw new AccessDeniedException("permission check failed: PermissionService not available");
        }

        // get user's permissions from database
        List<String> userPermissions;
        try {
            userPermissions = permissionService.getUserPermissions(authentication);
        } catch (Exception e) {
            log.error("error loading user permissions: {}", e.getMessage());
            throw new AccessDeniedException("failed to load user permissions");
        }

        log.debug("checking permissions. required: {}, user has: {}",
                Arrays.toString(requiredPermissions), userPermissions);

        // check if user has any of the required permissions
        boolean hasPermission = Arrays.stream(requiredPermissions)
                .anyMatch(userPermissions::contains);

        if (hasPermission) {
            log.debug("permission check passed");
            return;
        }

        log.warn("permission denied. user: {}, required: {}, has: {}",
                authentication.getName(), Arrays.toString(requiredPermissions), userPermissions);
        throw new AccessDeniedException("insufficient permissions. required: " + Arrays.toString(requiredPermissions));
    }

    /**
     * check if user is accessing their own data
     * looks for userId path variable and compares with authenticated user's database id
     */
    private boolean isSelfAccess(JoinPoint joinPoint, Authentication authentication) {
        if (permissionService == null) {
            return false;
        }

        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        Parameter[] parameters = method.getParameters();
        Object[] args = joinPoint.getArgs();

        // get authenticated user's database id
        UUID authenticatedUserId;
        try {
            authenticatedUserId = permissionService.getUserId(authentication);
            if (authenticatedUserId == null) {
                return false;
            }
        } catch (Exception e) {
            log.warn("error getting user id for self-access check: {}", e.getMessage());
            return false;
        }

        // look for userId parameter
        for (int i = 0; i < parameters.length; i++) {
            Parameter parameter = parameters[i];
            PathVariable pathVariable = parameter.getAnnotation(PathVariable.class);

            if (pathVariable != null && "userId".equals(pathVariable.value()) && args[i] != null) {
                UUID requestedUserId = (UUID) args[i];
                return authenticatedUserId.equals(requestedUserId);
            }
        }

        return false;
    }

    /**
     * checks if the authenticated user has the required roles from @RequireRole annotation.
     * extracts roles from JWT token and validates against required roles.
     * uses centralized JwtRoleExtractor to ensure consistency with RoleAuthorizationAspect.
     *
     * @param authentication the authentication object
     * @param roleAnnotation the @RequireRole annotation
     * @return true if user has required roles, false otherwise
     */
    private boolean hasRequiredRoles(Authentication authentication, RequireRole roleAnnotation) {
        // extract roles from JWT token using centralized utility
        Set<String> userRoles = JwtRoleExtractor.extractRoles(authentication);

        if (userRoles.isEmpty()) {
            log.debug("no roles found in JWT token");
            return false;
        }

        // get required roles from annotation
        List<String> requiredRoles = Arrays.asList(roleAnnotation.value());

        // check if token has required roles
        boolean hasAccess = roleAnnotation.requireAll()
            ? userRoles.containsAll(requiredRoles)  // AND logic
            : requiredRoles.stream().anyMatch(userRoles::contains);  // OR logic

        log.debug("role check in PermissionCheckAspect: userRoles={}, requiredRoles={}, requireAll={}, hasAccess={}",
                userRoles, requiredRoles, roleAnnotation.requireAll(), hasAccess);

        return hasAccess;
    }
}

