package com.iam.service;

import com.iam.dto.CreateResourceRequest;
import com.iam.dto.ResourceHierarchyDTO;
import com.iam.dto.UpdateResourceRequest;
import com.iam.entity.ResourceHierarchy;
import com.iam.exception.ResourceNotFoundException;
import com.iam.repository.ResourceHierarchyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * qcell
 * service for managing resource hierarchy
 * implements hierarchical resource structure for scope-based rbac
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ResourceHierarchyService {

    private final ResourceHierarchyRepository resourceHierarchyRepository;
    private final SecurityContextService securityContextService;
    private final AuditService auditService;

    /**
     * create a new resource in the hierarchy
     */
    @Transactional
    public ResourceHierarchyDTO createResource(CreateResourceRequest request, UUID providedTenantId) {
        // extract tenant id from jwt token or use provided tenantId
        UUID tenantId = providedTenantId;
        if (tenantId == null) {
            tenantId = securityContextService.getCustomerId();
            if (tenantId == null) {
                throw new IllegalArgumentException("tenantId is required for service principal authentication");
            }
        }

        String userEmail = securityContextService.getUserEmail();
        if (userEmail == null) {
            userEmail = "system";
        }

        log.info("Creating resource {} of type {} for tenant {}", request.getResourceName(), request.getResourceType(), tenantId);

        // validate parent resource if provided
        if (request.getParentResourceId() != null) {
            ResourceHierarchy parentResource = resourceHierarchyRepository.findByIdAndTenantId(request.getParentResourceId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Parent resource not found"));

            // check if resource name already exists under this parent
            if (resourceHierarchyRepository.existsByNameAndParent(request.getResourceName(), request.getParentResourceId(), tenantId)) {
                throw new IllegalArgumentException("Resource with name '" + request.getResourceName() + "' already exists under this parent");
            }
        } else {
            // root level resource
            if (resourceHierarchyRepository.existsByNameAtRoot(request.getResourceName(), tenantId)) {
                throw new IllegalArgumentException("Resource with name '" + request.getResourceName() + "' already exists at root level");
            }
        }

        // create resource entity
        LocalDateTime now = LocalDateTime.now();
        ResourceHierarchy resource = ResourceHierarchy.builder()
                .tenantId(tenantId)
                .parentResourceId(request.getParentResourceId())
                .resourceType(request.getResourceType())
                .resourceName(request.getResourceName())
                .description(request.getDescription())
                .isActive(true)
                .isDeleted(false)
                .createdAtUTC(now)
                .updatedAtUTC(now)
                .createdBy(userEmail)
                .updatedBy(userEmail)
                .build();

        resource = resourceHierarchyRepository.save(resource);

        log.info("Created resource {} with id {}", resource.getResourceName(), resource.getResourceId());

        // audit log for resource creation
        auditService.logResourceOperation(
                tenantId,
                "RESOURCE_CREATED",
                resource.getResourceId(),
                resource.getResourceName(),
                resource.getResourceType(),
                userEmail
        );

        return mapToDTO(resource);
    }

    /**
     * get resource by id
     */
    @Transactional(readOnly = true)
    public ResourceHierarchyDTO getResourceById(UUID resourceId, UUID tenantId) {
        log.info("Getting resource {} for tenant {}", resourceId, tenantId);

        ResourceHierarchy resource = resourceHierarchyRepository.findByIdAndTenantId(resourceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));

        return mapToDTO(resource);
    }

    /**
     * get all resources for a tenant
     */
    @Transactional(readOnly = true)
    public List<ResourceHierarchyDTO> getAllResources(UUID tenantId) {
        log.info("Getting all resources for tenant {}", tenantId);

        List<ResourceHierarchy> resources = resourceHierarchyRepository.findAllByTenantId(tenantId);

        return resources.stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    /**
     * get direct children of a resource (one level down)
     */
    @Transactional(readOnly = true)
    public List<ResourceHierarchyDTO> getChildren(UUID parentId, UUID tenantId) {
        log.info("Getting children of resource {} for tenant {}", parentId, tenantId);

        List<ResourceHierarchy> children = resourceHierarchyRepository.findChildrenByParentId(parentId, tenantId);

        return children.stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    /**
     * get all descendants of a resource (all levels down) using recursive query
     */
    @Transactional(readOnly = true)
    public List<ResourceHierarchyDTO> getAllDescendants(UUID parentId, UUID tenantId) {
        log.info("Getting all descendants of resource {} for tenant {}", parentId, tenantId);

        List<UUID> descendantIds = resourceHierarchyRepository.findAllDescendantIds(parentId, tenantId);

        // fetch full resource details for all descendants
        List<ResourceHierarchy> descendants = new ArrayList<>();
        for (UUID id : descendantIds) {
            resourceHierarchyRepository.findByIdAndTenantId(id, tenantId)
                    .ifPresent(descendants::add);
        }

        return descendants.stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    /**
     * check if a resource is a descendant of another resource
     */
    @Transactional(readOnly = true)
    public boolean isDescendantOf(UUID targetResourceId, UUID ancestorResourceId, UUID tenantId) {
        log.info("Checking if resource {} is descendant of {} for tenant {}",
                targetResourceId, ancestorResourceId, tenantId);

        int result = resourceHierarchyRepository.isDescendantOf(targetResourceId, ancestorResourceId, tenantId);
        return result == 1;
    }

    /**
     * update resource details
     */
    @Transactional
    public ResourceHierarchyDTO updateResource(UUID resourceId, UpdateResourceRequest request, UUID tenantId) {
        log.info("Updating resource {} for tenant {}", resourceId, tenantId);

        ResourceHierarchy resource = resourceHierarchyRepository.findByIdAndTenantId(resourceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));

        // get user email for audit
        String userEmail = securityContextService.getUserEmail();
        if (userEmail == null) {
            userEmail = "system";
        }

        // update only provided fields
        boolean updated = false;

        if (request.getResourceName() != null && !request.getResourceName().equals(resource.getResourceName())) {
            // check if new name already exists at same level
            if (resource.getParentResourceId() != null) {
                if (resourceHierarchyRepository.existsByNameAndParent(
                        request.getResourceName(), resource.getParentResourceId(), tenantId)) {
                    throw new IllegalArgumentException("Resource with name '" + request.getResourceName() +
                            "' already exists under this parent");
                }
            } else {
                if (resourceHierarchyRepository.existsByNameAtRoot(request.getResourceName(), tenantId)) {
                    throw new IllegalArgumentException("Resource with name '" + request.getResourceName() +
                            "' already exists at root level");
                }
            }
            resource.setResourceName(request.getResourceName());
            updated = true;
        }

        if (request.getDescription() != null) {
            resource.setDescription(request.getDescription());
            updated = true;
        }

        if (request.getIsActive() != null) {
            resource.setIsActive(request.getIsActive());
            updated = true;
        }

        if (updated) {
            resource.setUpdatedAtUTC(LocalDateTime.now());
            resource.setUpdatedBy(userEmail);
            resource = resourceHierarchyRepository.save(resource);
            log.info("Updated resource {}", resourceId);

            // audit log for resource update
            auditService.logResourceOperation(
                    tenantId,
                    "RESOURCE_UPDATED",
                    resource.getResourceId(),
                    resource.getResourceName(),
                    resource.getResourceType(),
                    userEmail
            );
        } else {
            log.info("No changes to update for resource {}", resourceId);
        }

        return mapToDTO(resource);
    }

    /**
     * delete (soft delete) a resource
     */
    @Transactional
    public void deleteResource(UUID resourceId, UUID tenantId) {
        log.info("Deleting resource {} for tenant {}", resourceId, tenantId);

        ResourceHierarchy resource = resourceHierarchyRepository.findByIdAndTenantId(resourceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));

        // check if resource has children
        List<ResourceHierarchy> children = resourceHierarchyRepository.findChildrenByParentId(resourceId, tenantId);
        if (!children.isEmpty()) {
            throw new IllegalStateException("Cannot delete resource with children. Delete children first.");
        }

        // get user email for audit
        String userEmail = securityContextService.getUserEmail();
        if (userEmail == null) {
            userEmail = "system";
        }

        // soft delete
        resource.setIsDeleted(true);
        resource.setDeletedAtUTC(LocalDateTime.now());
        resource.setDeletedBy(userEmail);
        resource.setUpdatedAtUTC(LocalDateTime.now());
        resource.setUpdatedBy(userEmail);

        resourceHierarchyRepository.save(resource);

        log.info("Deleted resource {}", resourceId);

        // audit log for resource deletion
        auditService.logResourceOperation(
                tenantId,
                "RESOURCE_DELETED",
                resource.getResourceId(),
                resource.getResourceName(),
                resource.getResourceType(),
                userEmail
        );
    }

    /**
     * map entity to dto
     */
    private ResourceHierarchyDTO mapToDTO(ResourceHierarchy resource) {
        return ResourceHierarchyDTO.builder()
                .resourceId(resource.getResourceId())
                .tenantId(resource.getTenantId())
                .parentResourceId(resource.getParentResourceId())
                .resourceType(resource.getResourceType())
                .resourceName(resource.getResourceName())
                .description(resource.getDescription())
                .isActive(resource.getIsActive())
                .createdAtUTC(resource.getCreatedAtUTC())
                .createdBy(resource.getCreatedBy())
                .updatedAtUTC(resource.getUpdatedAtUTC())
                .updatedBy(resource.getUpdatedBy())
                .build();
    }
}

