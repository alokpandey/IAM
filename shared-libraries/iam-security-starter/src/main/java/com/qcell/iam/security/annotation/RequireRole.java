/**
 * qcell
 * annotation for role-based authorization
 */
package com.qcell.iam.security.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * annotation to enforce role-based authorization on methods.
 * validates that authenticated user has at least one of the required roles.
 * 
 * example usage:
 * <pre>
 * {@code
 * @RequireRole({"user.admin", "user.write"})
 * public UserResponse createUser(UserRequest request) {
 *     // only users with user.admin or user.write role can execute this
 * }
 * }
 * </pre>
 * 
 * @since 1.0.0
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {
    
    /**
     * required roles (at least one must match).
     * 
     * @return array of role names
     */
    String[] value();
    
    /**
     * whether all roles are required (AND logic) instead of any (OR logic).
     * defaults to false (OR logic).
     * 
     * @return true if all roles required, false if any role is sufficient
     */
    boolean requireAll() default false;
}

