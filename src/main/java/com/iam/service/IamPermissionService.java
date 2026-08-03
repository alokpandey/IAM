package com.iam.service;

import com.iam.entity.ServicePrincipal;
import com.iam.entity.ServicePrincipalRole;
import com.iam.entity.RolePermission;
import com.iam.entity.User;
import com.iam.repository.ServicePrincipalRepository;
import com.iam.repository.ServicePrincipalRoleRepository;
import com.iam.repository.RolePermissionRepository;
import com.iam.repository.UserRepository;
import com.qcell.iam.security.service.PermissionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * qcell
 * implementation of PermissionService for IAM service
 * loads user and service principal permissions from database
 * used by PermissionCheckAspect for permission-based access control
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class IamPermissionService implements PermissionService {

    private final OpaAuthorizationService opaAuthorizationService;
    private final UserRepository userRepository;
    private final ServicePrincipalRepository servicePrincipalRepository;
    private final ServicePrincipalRoleRepository servicePrincipalRoleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final SecurityContextService securityContextService;

    @Override
    public List<String> getUserPermissions(Authentication authentication) {
        try {
            // check if this is a service principal
            if (isServicePrincipal(authentication)) {
                log.debug("loading permissions for service principal");
                return getServicePrincipalPermissions(authentication);
            }

            // handle user permissions
            UUID userId = getUserId(authentication);
            if (userId == null) {
                log.warn("user id not found for authentication: {}", authentication.getName());
                return Collections.emptyList();
            }

            UUID tenantId = securityContextService.getCustomerId();
            if (tenantId == null) {
                log.warn("tenant id not found for user: {}", userId);
                return Collections.emptyList();
            }

            return opaAuthorizationService.getUserPermissions(userId, tenantId);
        } catch (Exception e) {
            log.error("error loading user permissions: {}", e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    @Override
    public UUID getUserId(Authentication authentication) {
        try {
            // check if this is a service principal
            if (isServicePrincipal(authentication)) {
                log.debug("service principal detected - no user id available");
                return null;
            }

            // extract azure ad object id from jwt token
            String azureAdObjectId = getAzureAdObjectId(authentication);
            if (azureAdObjectId == null) {
                log.warn("azure ad object id not found in token");
                return null;
            }

            UUID objectIdUuid = UUID.fromString(azureAdObjectId);

            // look up user in database by azure ad object id
            User user = userRepository.findByIdentityProviderObjectId(objectIdUuid)
                    .orElse(null);

            if (user == null) {
                log.warn("user not found in database for azure ad object id: {}", azureAdObjectId);
                return null;
            }

            return user.getUserId();
        } catch (Exception e) {
            log.error("error getting user id: {}", e.getMessage(), e);
            return null;
        }
    }

    @Override
    public boolean hasPermission(Authentication authentication, String permission) {
        List<String> userPermissions = getUserPermissions(authentication);
        return userPermissions.contains(permission);
    }

    /**
     * check if the token is from a service principal (client credentials flow)
     */
    private boolean isServicePrincipal(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken)) {
            return false;
        }

        Jwt jwt = ((JwtAuthenticationToken) authentication).getToken();
        
        // service principal tokens have 'oid' but no 'preferred_username' or 'upn'
        String oid = jwt.getClaimAsString("oid");
        String preferredUsername = jwt.getClaimAsString("preferred_username");
        String upn = jwt.getClaimAsString("upn");

        return oid != null && preferredUsername == null && upn == null;
    }

    /**
     * get azure ad object id from jwt token
     */
    private String getAzureAdObjectId(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken)) {
            return null;
        }

        Jwt jwt = ((JwtAuthenticationToken) authentication).getToken();
        return jwt.getClaimAsString("oid");
    }

    /**
     * get permissions for service principal
     * loads permissions from ServicePrincipalRoles and RolePermissions tables
     */
    private List<String> getServicePrincipalPermissions(Authentication authentication) {
        try {
            // get azure ad object id from jwt token
            String objectId = getAzureAdObjectId(authentication);
            if (objectId == null) {
                log.warn("object id not found in service principal token");
                return Collections.emptyList();
            }

            // find service principal by object id
            ServicePrincipal sp = servicePrincipalRepository.findByObjectId(objectId)
                    .orElse(null);

            if (sp == null) {
                log.warn("service principal not found in database for object id: {}", objectId);
                return Collections.emptyList();
            }

            log.debug("found service principal: id={}, displayName={}", sp.getServicePrincipalId(), sp.getDisplayName());

            // get service principal's role assignments
            List<ServicePrincipalRole> spRoles = servicePrincipalRoleRepository
                    .findActiveByServicePrincipalId(sp.getServicePrincipalId());

            if (spRoles.isEmpty()) {
                log.debug("service principal has no role assignments");
                return Collections.emptyList();
            }

            // collect all unique permissions from all assigned roles
            Set<String> permissions = new HashSet<>();
            for (ServicePrincipalRole spRole : spRoles) {
                List<RolePermission> rolePermissions = rolePermissionRepository
                        .findActiveByRoleId(spRole.getRoleId());

                rolePermissions.forEach(perm -> permissions.add(perm.getPermissionAction()));
            }

            List<String> result = new ArrayList<>(permissions);
            Collections.sort(result);
            log.debug("found {} unique permissions for service principal", result.size());
            log.debug("service principal permissions: {}", result);
            return result;

        } catch (Exception e) {
            log.error("error loading service principal permissions: {}", e.getMessage(), e);
            return Collections.emptyList();
        }
    }
}

