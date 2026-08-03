package com.qcell.iam.security.service;

import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.UUID;

/**
 * qcell
 * service interface for loading user permissions from database
 * this is an optional dependency that applications can implement
 * to enable database-backed permission checks
 * 
 * the PermissionCheckAspect will use this service if available
 * to load user permissions instead of relying on JWT token claims
 */
public interface PermissionService {

    /**
     * get all permissions for the authenticated user
     * 
     * @param authentication spring security authentication object
     * @return list of permission strings (e.g., "iam.role.create", "iam.resource.read")
     */
    List<String> getUserPermissions(Authentication authentication);

    /**
     * get the database user id for the authenticated user
     * used for self-access checks (allowSelf=true)
     *
     * @param authentication spring security authentication object
     * @return user id from database, or null if not found
     */
    UUID getUserId(Authentication authentication);

    /**
     * check if the authenticated user has a specific permission
     *
     * @param authentication spring security authentication object
     * @param permission permission to check (e.g., "iam.role.create")
     * @return true if user has the permission, false otherwise
     */
    boolean hasPermission(Authentication authentication, String permission);
}

