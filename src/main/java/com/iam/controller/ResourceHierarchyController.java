package com.iam.controller;

import com.iam.dto.CreateResourceRequest;
import com.iam.dto.ResourceHierarchyDTO;
import com.iam.dto.UpdateResourceRequest;
import com.iam.exception.InvalidRequestException;
import com.iam.service.ResourceHierarchyService;
import com.iam.service.SecurityContextService;
import com.qcell.iam.security.annotation.RequirePermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * qcell
 * rest controller for resource hierarchy management
 * provides endpoints for creating and querying hierarchical resources
 * requires specific iam permissions for operations
 */
@RestController
@RequestMapping("/resource-hierarchy")
@RequiredArgsConstructor
@Slf4j
public class ResourceHierarchyController {

    private final ResourceHierarchyService resourceHierarchyService;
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
     * create a new resource in the hierarchy
     * requires iam.resource.create permission
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @PostMapping
    @RequirePermission("iam.resource.create")
    public ResponseEntity<ResourceHierarchyDTO> createResource(
            @Valid @RequestBody CreateResourceRequest request,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Creating resource: {}", request.getResourceName());

        UUID effectiveTenantId = resolveTenantId(tenantId);
        ResourceHierarchyDTO resource = resourceHierarchyService.createResource(request, effectiveTenantId);

        return ResponseEntity.status(HttpStatus.CREATED).body(resource);
    }

    /**
     * get resource by id
     * requires iam.resource.read permission
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @GetMapping("/{resourceId}")
    @RequirePermission("iam.resource.read")
    public ResponseEntity<ResourceHierarchyDTO> getResource(
            @PathVariable UUID resourceId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Getting resource: {}", resourceId);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        ResourceHierarchyDTO resource = resourceHierarchyService.getResourceById(resourceId, effectiveTenantId);

        return ResponseEntity.ok(resource);
    }

    /**
     * get all resources for a tenant
     * requires iam.resource.read permission
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @GetMapping
    @RequirePermission("iam.resource.read")
    public ResponseEntity<List<ResourceHierarchyDTO>> getAllResources(
            @RequestParam(required = false) UUID tenantId) {
        log.info("Getting all resources for tenant: {}", tenantId);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        List<ResourceHierarchyDTO> resources = resourceHierarchyService.getAllResources(effectiveTenantId);

        return ResponseEntity.ok(resources);
    }

    /**
     * get children of a resource
     * requires iam.resource.read permission
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @GetMapping("/{parentId}/children")
    @RequirePermission("iam.resource.read")
    public ResponseEntity<List<ResourceHierarchyDTO>> getChildren(
            @PathVariable UUID parentId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Getting children of resource: {}", parentId);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        List<ResourceHierarchyDTO> children = resourceHierarchyService.getChildren(parentId, effectiveTenantId);

        return ResponseEntity.ok(children);
    }

    /**
     * update resource details
     * requires iam.resource.update permission
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @PutMapping("/{resourceId}")
    @RequirePermission("iam.resource.update")
    public ResponseEntity<ResourceHierarchyDTO> updateResource(
            @PathVariable UUID resourceId,
            @Valid @RequestBody UpdateResourceRequest request,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Updating resource: {}", resourceId);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        ResourceHierarchyDTO resource = resourceHierarchyService.updateResource(resourceId, request, effectiveTenantId);

        return ResponseEntity.ok(resource);
    }

    /**
     * delete (soft delete) a resource
     * requires iam.resource.delete permission
     * for service principal tokens, tenantId must be provided as query parameter
     */
    @DeleteMapping("/{resourceId}")
    @RequirePermission("iam.resource.delete")
    public ResponseEntity<Void> deleteResource(
            @PathVariable UUID resourceId,
            @RequestParam(required = false) UUID tenantId) {
        log.info("Deleting resource: {}", resourceId);

        UUID effectiveTenantId = resolveTenantId(tenantId);
        resourceHierarchyService.deleteResource(resourceId, effectiveTenantId);

        return ResponseEntity.noContent().build();
    }
}

