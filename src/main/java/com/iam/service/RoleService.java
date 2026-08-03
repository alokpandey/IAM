package com.iam.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iam.dto.CreateRoleRequest;
import com.iam.dto.RoleDTO;
import com.iam.dto.RolePermissionDTO;
import com.iam.entity.Role;
import com.iam.entity.RolePermission;
import com.iam.exception.ResourceAlreadyExistsException;
import com.iam.repository.RolePermissionRepository;
import com.iam.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * qcell
 * service for role management operations
 * handles role creation, validation, and permission assignment
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RoleService {

    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final SecurityContextService securityContextService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * get all roles for a tenant or all system roles
     * if tenantId is not provided and user is service principal, returns system roles
     * if tenantId is provided, returns roles for that tenant
     *
     * @param providedTenantId tenant id (optional)
     * @return list of roles
     */
    public List<RoleDTO> getAllRoles(UUID providedTenantId) {
        // extract tenant id from jwt token (tenant isolation) or use provided tenantId
        UUID tenantId = providedTenantId;
        if (tenantId == null) {
            // try to get from security context (only if authenticated)
            try {
                tenantId = securityContextService.getCustomerId();
            } catch (Exception e) {
                // no authentication or invalid token - will return system roles
                log.debug("No authentication context available, will return system roles");
            }
        }

        List<Role> roles;

        if (tenantId == null) {
            // no tenant id available - return system roles (for CLI usage)
            log.info("Getting all system roles");
            roles = roleRepository.findAllSystemRoles();
        } else {
            // tenant id available - return tenant-specific roles
            log.info("Getting all roles for tenant: {}", tenantId);
            roles = roleRepository.findAllActiveByTenantId(tenantId);
        }

        // remove duplicates (caused by LEFT JOIN FETCH) and sort by role name
        return roles.stream()
                .distinct()
                .sorted((r1, r2) -> r1.getRoleName().compareTo(r2.getRoleName()))
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    /**
     * get all roles applicable to a specific scope type
     * returns both system roles and tenant-specific roles that can be assigned at the given scope
     *
     * @param scopeType the scope type (ORGANIZATION, COUNTRY, REGION, SITE, DEVICE)
     * @param providedTenantId tenant id (optional - if provided, includes tenant-specific roles)
     * @return list of roles applicable to the scope
     */
    @Transactional(readOnly = true)
    public List<RoleDTO> getRolesByScope(String scopeType, UUID providedTenantId) {
        // validate scope type
        if (!isValidScopeType(scopeType)) {
            throw new IllegalArgumentException(
                    "Invalid scope type. Allowed values: ORGANIZATION, COUNTRY, REGION, SITE, DEVICE");
        }

        // extract tenant id from jwt token or use provided tenantId
        UUID tenantId = providedTenantId;
        if (tenantId == null) {
            try {
                tenantId = securityContextService.getCustomerId();
            } catch (Exception e) {
                log.debug("No authentication context available");
            }
        }

        log.info("Getting roles applicable to scope: {} for tenant: {}", scopeType, tenantId);

        List<Role> roles = roleRepository.findByScopeType(scopeType, tenantId);

        // manually load permissions for each role (since native query doesn't support fetch joins)
        roles.forEach(role -> {
            if (role.getPermissions() != null) {
                role.getPermissions().size(); // trigger lazy loading
            }
        });

        return roles.stream()
                .distinct()
                .sorted((r1, r2) -> r1.getRoleName().compareTo(r2.getRoleName()))
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    /**
     * validate if scope type is valid
     */
    private boolean isValidScopeType(String scopeType) {
        return scopeType != null && (
                scopeType.equals("ORGANIZATION") ||
                scopeType.equals("COUNTRY") ||
                scopeType.equals("REGION") ||
                scopeType.equals("SITE") ||
                scopeType.equals("DEVICE")
        );
    }

    /**
     * create a new role with permissions
     * for service principal tokens, tenantId must be provided as parameter
     *
     * @param request role creation request
     * @param providedTenantId tenant id (required for service principal authentication)
     * @return created role dto
     */
    @Transactional
    public RoleDTO createRole(CreateRoleRequest request, UUID providedTenantId) {
        // extract tenant id from jwt token (tenant isolation) or use provided tenantId
        // null tenantId is allowed for creating system roles
        UUID tenantId = providedTenantId;
        if (tenantId == null) {
            tenantId = securityContextService.getCustomerId();
            // allow null tenantId for system roles - no error thrown
        }

        String userEmail = securityContextService.getUserEmail();
        boolean isSystemRole = (tenantId == null);

        // system roles can only be created by service principals (M2M auth)
        if (isSystemRole && !securityContextService.isServicePrincipal()) {
            throw new IllegalArgumentException("System roles can only be created by service principals");
        }

        log.info("Creating role: {} for tenant: {} (system role: {})", request.getRoleName(), tenantId, isSystemRole);

        // validate role name uniqueness - use different query for system roles due to SQL NULL semantics
        boolean roleExists;
        if (isSystemRole) {
            roleExists = roleRepository.existsByRoleNameAndTenantIdIsNull(request.getRoleName());
        } else {
            roleExists = roleRepository.existsByRoleNameAndTenantId(request.getRoleName(), tenantId);
        }
        if (roleExists) {
            throw new ResourceAlreadyExistsException("Role already exists: " + request.getRoleName());
        }

        // validate applicable scopes format (should be valid json array)
        // for system roles, applicable scopes is optional
        validateApplicableScopes(request.getApplicableScopes(), isSystemRole);

        // create role entity
        LocalDateTime now = LocalDateTime.now();
        Role role = Role.builder()
                .tenantId(tenantId)
                .roleName(request.getRoleName())
                .description(request.getDescription())
                .applicableScopes(request.getApplicableScopes())
                .isSystemRole(isSystemRole)
                .isActive(true)
                .isDeleted(false)
                .createdAtUTC(now)
                .updatedAtUTC(now)
                .createdBy(userEmail != null ? userEmail : "system")
                .updatedBy(userEmail != null ? userEmail : "system")
                .build();

        // save role first to get generated id
        role = roleRepository.save(role);

        // create and save permissions
        if (request.getPermissions() != null && !request.getPermissions().isEmpty()) {
            for (RolePermissionDTO permDto : request.getPermissions()) {
                RolePermission permission = RolePermission.builder()
                        .tenantId(tenantId)
                        .roleId(role.getRoleId())
                        .permissionAction(permDto.getPermissionAction())
                        .resourceType(permDto.getResourceType())
                        .conditions(permDto.getConditions())
                        .isActive(true)
                        .isDeleted(false)
                        .createdAtUTC(now)
                        .updatedAtUTC(now)
                        .createdBy(userEmail)
                        .updatedBy(userEmail)
                        .build();

                rolePermissionRepository.save(permission);
                role.addPermission(permission);
            }
        }

        // audit log
        auditService.logAction(
                tenantId,
                null, // userId not available from email
                "ROLE_CREATED",
                "Role",
                role.getRoleId().toString(),
                "Created role: " + role.getRoleName(),
                true
        );

        log.info("Role created successfully: {} with {} permissions", role.getRoleName(), role.getPermissions().size());

        return mapToDTO(role);
    }

    /**
     * validate applicable scopes json format
     * for system roles, applicable scopes is optional
     */
    private void validateApplicableScopes(String applicableScopes, boolean isSystemRole) {
        // for system roles, applicable scopes is optional
        if (isSystemRole && (applicableScopes == null || applicableScopes.trim().isEmpty())) {
            log.info("Skipping applicable scopes validation for system role");
            return;
        }

        // for tenant roles, applicable scopes is required
        if (applicableScopes == null || applicableScopes.trim().isEmpty()) {
            throw new IllegalArgumentException("Applicable scopes cannot be empty for tenant roles");
        }

        try {
            JsonNode node = objectMapper.readTree(applicableScopes.trim());
            if (!node.isArray()) {
                throw new IllegalArgumentException("Applicable scopes must be a valid JSON array");
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("Applicable scopes must be a valid JSON array: " + e.getMessage());
        }
    }

    /**
     * map role entity to dto
     */
    private RoleDTO mapToDTO(Role role) {
        List<RolePermissionDTO> permissionDTOs = role.getPermissions().stream()
                .filter(p -> !p.getIsDeleted())
                .map(p -> RolePermissionDTO.builder()
                        .permissionAction(p.getPermissionAction())
                        .resourceType(p.getResourceType())
                        .conditions(p.getConditions())
                        .build())
                .collect(Collectors.toList());

        return RoleDTO.builder()
                .roleId(role.getRoleId())
                .tenantId(role.getTenantId())
                .roleName(role.getRoleName())
                .description(role.getDescription())
                .applicableScopes(role.getApplicableScopes())
                .isSystemRole(role.getIsSystemRole())
                .permissions(permissionDTOs)
                .isActive(role.getIsActive())
                .createdAtUTC(role.getCreatedAtUTC())
                .createdBy(role.getCreatedBy())
                .updatedAtUTC(role.getUpdatedAtUTC())
                .updatedBy(role.getUpdatedBy())
                .build();
    }
}

