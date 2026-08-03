package com.qcell.iam.security.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * qcell
 * annotation to require specific permissions for accessing an endpoint
 * validates that the authenticated user has at least one of the specified permissions
 * used for fine-grained access control in rbac system
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequirePermission {
    
    /**
     * list of permissions required to access the endpoint
     * user must have at least one of these permissions
     * examples: "iam.role-assignment.create", "iam.resource.read"
     */
    String[] value();
    
    /**
     * whether to allow self-service access
     * if true, users can access their own data without the permission
     * useful for endpoints like /role-assignments/me
     */
    boolean allowSelf() default false;
}

