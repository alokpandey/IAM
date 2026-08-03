package com.iam.controller;

import com.iam.dto.RegisterServicePrincipalRequest;
import com.iam.dto.ServicePrincipalDTO;
import com.iam.service.SecurityContextService;
import com.iam.service.ServicePrincipalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * qcell
 * controller for service principal management
 * provides endpoints for registering, listing, and deleting service principals
 */
@RestController
@RequestMapping("/service-principals")
@RequiredArgsConstructor
@Slf4j
public class ServicePrincipalController {

    private final ServicePrincipalService servicePrincipalService;
    private final SecurityContextService securityContextService;

    /**
     * resolve tenant id from provided parameter or jwt token
     * SECURITY: Validates caller-supplied tenantId against JWT claim for user tokens
     */
    private UUID resolveTenantId(UUID providedTenantId) {
        UUID jwtTenantId = securityContextService.getCustomerId();

        if (providedTenantId == null) {
            if (jwtTenantId == null) {
                throw new IllegalArgumentException("tenantId is required (not available in token)");
            }
            return jwtTenantId;
        }

        if (jwtTenantId != null && !jwtTenantId.equals(providedTenantId)) {
            log.error("Tenant ID mismatch - JWT: {}, Provided: {}", jwtTenantId, providedTenantId);
            throw new SecurityException("tenantId parameter does not match authenticated user's tenant");
        }

        return providedTenantId;
    }

    /**
     * register a service principal
     * POST /api/service-principals
     */
    @PostMapping
    public ResponseEntity<ServicePrincipalDTO> registerServicePrincipal(
            @Valid @RequestBody RegisterServicePrincipalRequest request,
            Authentication authentication) {
        
        log.info("POST /api/service-principals - Register service principal: {}", request.getDisplayName());
        
        String userEmail = authentication.getName();
        ServicePrincipalDTO result = servicePrincipalService.registerServicePrincipal(request, userEmail);
        
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    /**
     * list all service principals for the authenticated tenant
     * GET /api/service-principals
     */
    @GetMapping
    public ResponseEntity<List<ServicePrincipalDTO>> listServicePrincipals(
            @RequestParam(required = false) UUID tenantId,
            Authentication authentication) {
        
        log.info("GET /api/service-principals - List service principals");

        UUID effectiveTenantId = resolveTenantId(tenantId);
        List<ServicePrincipalDTO> servicePrincipals = servicePrincipalService.listServicePrincipals(effectiveTenantId);
        
        return ResponseEntity.ok(servicePrincipals);
    }

    /**
     * get service principal by client id
     * GET /api/service-principals/{clientId}
     */
    @GetMapping("/{clientId}")
    public ResponseEntity<ServicePrincipalDTO> getServicePrincipal(
            @PathVariable String clientId,
            Authentication authentication) {
        
        log.info("GET /api/service-principals/{} - Get service principal", clientId);
        
        ServicePrincipalDTO servicePrincipal = servicePrincipalService.getByClientId(clientId);
        
        return ResponseEntity.ok(servicePrincipal);
    }

    /**
     * delete service principal
     * DELETE /api/service-principals/{clientId}
     */
    @DeleteMapping("/{clientId}")
    public ResponseEntity<Void> deleteServicePrincipal(
            @PathVariable String clientId,
            Authentication authentication) {
        
        log.info("DELETE /api/service-principals/{} - Delete service principal", clientId);
        
        String userEmail = authentication.getName();
        servicePrincipalService.deleteServicePrincipal(clientId, userEmail);
        
        return ResponseEntity.noContent().build();
    }
}

