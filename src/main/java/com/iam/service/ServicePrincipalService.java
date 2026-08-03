package com.iam.service;

import com.iam.dto.RegisterServicePrincipalRequest;
import com.iam.dto.ServicePrincipalDTO;
import com.iam.entity.Role;
import com.iam.entity.ServicePrincipal;
import com.iam.entity.ServicePrincipalRole;
import com.iam.exception.ResourceAlreadyExistsException;
import com.iam.exception.ResourceNotFoundException;
import com.iam.repository.RoleRepository;
import com.iam.repository.ServicePrincipalRepository;
import com.iam.repository.ServicePrincipalRoleRepository;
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
 * service for managing service principals
 * handles registration, listing, and deletion of service principals
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ServicePrincipalService {

    private final ServicePrincipalRepository servicePrincipalRepository;
    private final ServicePrincipalRoleRepository servicePrincipalRoleRepository;
    private final RoleRepository roleRepository;
    private final SecurityContextService securityContextService;

    /**
     * register a service principal in iam
     * called after sp is created in azure ad
     */
    @Transactional
    public ServicePrincipalDTO registerServicePrincipal(RegisterServicePrincipalRequest request, String userEmail) {
        log.info("Registering service principal: clientId={}, displayName={}, scope={}",
                request.getClientId(), request.getDisplayName(), request.getScope());

        // check if already exists
        if (servicePrincipalRepository.existsByClientId(request.getClientId())) {
            throw new ResourceAlreadyExistsException("Service principal with client ID " + request.getClientId() + " already exists");
        }

        // determine scope (default to customer)
        String scope = request.getScope() != null ? request.getScope() : "customer";

        // validate scope value
        if (!"customer".equals(scope) && !"system".equals(scope)) {
            throw new IllegalArgumentException("Scope must be either 'customer' or 'system'");
        }

        // get tenant id based on scope
        UUID tenantId = null;
        if ("customer".equals(scope)) {
            // customer scope requires tenantId
            if (request.getTenantId() != null && !request.getTenantId().isEmpty()) {
                try {
                    tenantId = UUID.fromString(request.getTenantId());
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("Invalid tenantId format: " + request.getTenantId());
                }
            } else {
                // try to get from security context
                tenantId = securityContextService.getCustomerId();
            }

            if (tenantId == null) {
                throw new IllegalArgumentException("TenantId is required for customer-scoped service principals");
            }
        } else {
            // system scope should not have tenantId
            if (request.getTenantId() != null && !request.getTenantId().isEmpty()) {
                throw new IllegalArgumentException("System-scoped service principals should not have a tenantId");
            }
            tenantId = null;
        }

        // parse secret expiration date
        LocalDateTime secretExpiresAt = null;
        if (request.getSecretExpiresAt() != null && !request.getSecretExpiresAt().isEmpty()) {
            try {
                // try parsing as date-time first
                secretExpiresAt = LocalDateTime.parse(request.getSecretExpiresAt());
            } catch (Exception e1) {
                try {
                    // try parsing as date only (add T00:00:00)
                    secretExpiresAt = LocalDateTime.parse(request.getSecretExpiresAt() + "T00:00:00");
                } catch (Exception e2) {
                    log.warn("Could not parse secretExpiresAt: {}", request.getSecretExpiresAt());
                }
            }
        }

        // create service principal entity
        LocalDateTime now = LocalDateTime.now();
        ServicePrincipal sp = ServicePrincipal.builder()
                .tenantId(tenantId)
                .clientId(request.getClientId())
                .displayName(request.getDisplayName())
                .description(request.getDescription())
                .principalType(request.getPrincipalType())
                .scope(scope)
                .objectId(request.getObjectId())
                .secretExpiresAt(secretExpiresAt)
                .isActive(true)
                .isDeleted(false)
                .createdAtUTC(now)
                .updatedAtUTC(now)
                .createdBy(userEmail)
                .updatedBy(userEmail)
                .build();

        sp = servicePrincipalRepository.save(sp);
        log.info("Service principal registered: id={}, scope={}", sp.getServicePrincipalId(), sp.getScope());

        // assign roles if provided
        if (request.getRoles() != null && !request.getRoles().isEmpty()) {
            if ("customer".equals(scope)) {
                // customer scope: assign tenant-specific roles
                assignCustomerRoles(sp.getServicePrincipalId(), tenantId, request.getRoles(), userEmail);
            } else if ("system".equals(scope)) {
                // system scope: assign system roles only
                assignSystemRoles(sp.getServicePrincipalId(), request.getRoles(), userEmail);
            }
        }

        return toDTO(sp);
    }

    /**
     * assign customer-specific roles to a service principal
     * roles must belong to the specified tenant
     */
    @Transactional
    public void assignCustomerRoles(UUID servicePrincipalId, UUID tenantId, List<String> roleNames, String userEmail) {
        log.info("Assigning customer roles to service principal: spId={}, tenantId={}, roles={}",
                servicePrincipalId, tenantId, roleNames);

        if (tenantId == null) {
            throw new IllegalArgumentException("TenantId is required for customer role assignment");
        }

        LocalDateTime now = LocalDateTime.now();

        for (String roleName : roleNames) {
            // find role by name and tenant - must belong to the specified tenant
            Role role = roleRepository.findByRoleNameAndTenantId(roleName, tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Role not found for tenant: " + roleName + " (tenantId: " + tenantId + ")"));

            // verify it's not a system role
            if (role.getIsSystemRole()) {
                throw new IllegalArgumentException(
                        "Cannot assign system role '" + roleName + "' to customer-scoped service principal");
            }

            // check if already assigned
            if (!servicePrincipalRoleRepository.hasRole(servicePrincipalId, role.getRoleId())) {
                ServicePrincipalRole spRole = ServicePrincipalRole.builder()
                        .servicePrincipalId(servicePrincipalId)
                        .roleId(role.getRoleId())
                        .tenantId(tenantId)
                        .isActive(true)
                        .isDeleted(false)
                        .createdAtUTC(now)
                        .updatedAtUTC(now)
                        .createdBy(userEmail)
                        .updatedBy(userEmail)
                        .build();

                servicePrincipalRoleRepository.save(spRole);
                log.info("Customer role assigned: spId={}, roleId={}, roleName={}",
                        servicePrincipalId, role.getRoleId(), roleName);
            }
        }
    }

    /**
     * assign system roles to a service principal
     * only system roles (IsSystemRole = true) can be assigned
     */
    @Transactional
    public void assignSystemRoles(UUID servicePrincipalId, List<String> roleNames, String userEmail) {
        log.info("Assigning system roles to service principal: spId={}, roles={}", servicePrincipalId, roleNames);

        LocalDateTime now = LocalDateTime.now();

        for (String roleName : roleNames) {
            // find system role by name (tenantId should be null for system roles)
            Role role = roleRepository.findSystemRoleByName(roleName)
                    .orElseThrow(() -> new ResourceNotFoundException("System role not found: " + roleName));

            // verify it's a system role
            if (!role.getIsSystemRole()) {
                throw new IllegalArgumentException(
                        "Role '" + roleName + "' is not a system role. Only system roles can be assigned to system-scoped service principals");
            }

            // check if already assigned
            if (!servicePrincipalRoleRepository.hasRole(servicePrincipalId, role.getRoleId())) {
                ServicePrincipalRole spRole = ServicePrincipalRole.builder()
                        .servicePrincipalId(servicePrincipalId)
                        .roleId(role.getRoleId())
                        .tenantId(null) // system roles have no tenant
                        .isActive(true)
                        .isDeleted(false)
                        .createdAtUTC(now)
                        .updatedAtUTC(now)
                        .createdBy(userEmail)
                        .updatedBy(userEmail)
                        .build();

                servicePrincipalRoleRepository.save(spRole);
                log.info("System role assigned: spId={}, roleId={}, roleName={}",
                        servicePrincipalId, role.getRoleId(), roleName);
            }
        }
    }

    /**
     * list all service principals
     * returns customer-scoped SPs for the given tenant + all system-scoped SPs
     * if tenantId is null, returns only system-scoped SPs
     */
    @Transactional(readOnly = true)
    public List<ServicePrincipalDTO> listServicePrincipals(UUID tenantId) {
        log.info("Listing service principals for tenant: {}", tenantId);

        List<ServicePrincipal> servicePrincipals;

        if (tenantId != null) {
            // get customer-scoped SPs for this tenant + all system-scoped SPs
            servicePrincipals = servicePrincipalRepository.findByTenantIdOrSystemScope(tenantId);
            log.info("Found {} service principals (customer + system scope)", servicePrincipals.size());
        } else {
            // get only system-scoped SPs
            servicePrincipals = servicePrincipalRepository.findSystemScopedServicePrincipals();
            log.info("Found {} system-scoped service principals", servicePrincipals.size());
        }

        return servicePrincipals.stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * get service principal by client id
     */
    @Transactional(readOnly = true)
    public ServicePrincipalDTO getByClientId(String clientId) {
        log.info("Getting service principal by client ID: {}", clientId);

        ServicePrincipal sp = servicePrincipalRepository.findByClientId(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Service principal not found: " + clientId));

        return toDTO(sp);
    }

    /**
     * delete service principal (soft delete)
     */
    @Transactional
    public void deleteServicePrincipal(String clientId, String userEmail) {
        log.info("Deleting service principal: clientId={}", clientId);

        ServicePrincipal sp = servicePrincipalRepository.findByClientId(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Service principal not found: " + clientId));

        // soft delete
        sp.setIsDeleted(true);
        sp.setIsActive(false);
        sp.setDeletedAtUTC(LocalDateTime.now());
        sp.setDeletedBy(userEmail);

        servicePrincipalRepository.save(sp);

        // soft delete role assignments
        servicePrincipalRoleRepository.softDeleteByServicePrincipalId(sp.getServicePrincipalId());

        log.info("Service principal deleted: id={}", sp.getServicePrincipalId());
    }

    /**
     * convert entity to dto
     */
    private ServicePrincipalDTO toDTO(ServicePrincipal sp) {
        // get assigned roles
        List<ServicePrincipalRole> spRoles = servicePrincipalRoleRepository.findActiveByServicePrincipalId(sp.getServicePrincipalId());

        List<String> roleNames = spRoles.stream()
                .map(spr -> roleRepository.findById(spr.getRoleId()))
                .filter(opt -> opt.isPresent())
                .map(opt -> opt.get().getRoleName())
                .collect(Collectors.toList());

        return ServicePrincipalDTO.builder()
                .servicePrincipalId(sp.getServicePrincipalId())
                .tenantId(sp.getTenantId())
                .clientId(sp.getClientId())
                .displayName(sp.getDisplayName())
                .description(sp.getDescription())
                .principalType(sp.getPrincipalType())
                .scope(sp.getScope())
                .objectId(sp.getObjectId())
                .roles(roleNames)
                .secretExpiresAt(sp.getSecretExpiresAt())
                .isActive(sp.getIsActive())
                .createdAtUTC(sp.getCreatedAtUTC())
                .createdBy(sp.getCreatedBy())
                .build();
    }
}

