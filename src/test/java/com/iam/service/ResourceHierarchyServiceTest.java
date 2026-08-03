package com.iam.service;

import com.iam.dto.CreateResourceRequest;
import com.iam.dto.ResourceHierarchyDTO;
import com.iam.dto.UpdateResourceRequest;
import com.iam.entity.ResourceHierarchy;
import com.iam.exception.ResourceNotFoundException;
import com.iam.repository.ResourceHierarchyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * qcell
 * unit tests for resource hierarchy service
 * tests resource creation, hierarchy traversal, and recursive queries
 */
@ExtendWith(MockitoExtension.class)
class ResourceHierarchyServiceTest {

    @Mock
    private ResourceHierarchyRepository resourceHierarchyRepository;

    @Mock
    private SecurityContextService securityContextService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private ResourceHierarchyService resourceHierarchyService;

    private UUID tenantId;
    private UUID organizationId;
    private UUID countryId;
    private UUID siteId;
    private UUID deviceId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        organizationId = UUID.randomUUID();
        countryId = UUID.randomUUID();
        siteId = UUID.randomUUID();
        deviceId = UUID.randomUUID();
    }

    @Test
    void createResource_shouldCreateOrganization_whenValidRequest() {
        CreateResourceRequest request = CreateResourceRequest.builder()
                .resourceName("QCell Energy")
                .resourceType("ORGANIZATION")
                .parentResourceId(null)
                .build();

        ResourceHierarchy savedResource = createResourceEntity(organizationId, "QCell Energy", "ORGANIZATION", null);

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(resourceHierarchyRepository.existsByNameAtRoot(eq("QCell Energy"), eq(tenantId))).thenReturn(false);
        when(resourceHierarchyRepository.save(any(ResourceHierarchy.class))).thenReturn(savedResource);

        ResourceHierarchyDTO result = resourceHierarchyService.createResource(request, tenantId);

        assertThat(result).isNotNull();
        assertThat(result.getResourceName()).isEqualTo("QCell Energy");
        assertThat(result.getResourceType()).isEqualTo("ORGANIZATION");
        assertThat(result.getParentResourceId()).isNull();

        verify(resourceHierarchyRepository).save(any(ResourceHierarchy.class));
    }

    @Test
    void createResource_shouldCreateCountry_whenValidParent() {
        CreateResourceRequest request = CreateResourceRequest.builder()
                .resourceName("United States")
                .resourceType("COUNTRY")
                .parentResourceId(organizationId)
                .build();

        ResourceHierarchy parentResource = createResourceEntity(organizationId, "QCell Energy", "ORGANIZATION", null);
        ResourceHierarchy savedResource = createResourceEntity(countryId, "United States", "COUNTRY", organizationId);

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(organizationId), eq(tenantId)))
                .thenReturn(Optional.of(parentResource));
        when(resourceHierarchyRepository.existsByNameAndParent(eq("United States"), eq(organizationId), eq(tenantId)))
                .thenReturn(false);
        when(resourceHierarchyRepository.save(any(ResourceHierarchy.class))).thenReturn(savedResource);

        ResourceHierarchyDTO result = resourceHierarchyService.createResource(request, tenantId);

        assertThat(result).isNotNull();
        assertThat(result.getResourceName()).isEqualTo("United States");
        assertThat(result.getResourceType()).isEqualTo("COUNTRY");
        assertThat(result.getParentResourceId()).isEqualTo(organizationId);

        verify(resourceHierarchyRepository).save(any(ResourceHierarchy.class));
    }

    @Test
    void createResource_shouldThrowException_whenDuplicateNameAtRoot() {
        CreateResourceRequest request = CreateResourceRequest.builder()
                .resourceName("QCell Energy")
                .resourceType("ORGANIZATION")
                .build();

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(resourceHierarchyRepository.existsByNameAtRoot(eq("QCell Energy"), eq(tenantId))).thenReturn(true);

        assertThatThrownBy(() -> resourceHierarchyService.createResource(request, tenantId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already exists at root level");

        verify(resourceHierarchyRepository, never()).save(any());
    }

    @Test
    void createResource_shouldThrowException_whenDuplicateNameUnderParent() {
        CreateResourceRequest request = CreateResourceRequest.builder()
                .resourceName("United States")
                .resourceType("COUNTRY")
                .parentResourceId(organizationId)
                .build();

        ResourceHierarchy parentResource = createResourceEntity(organizationId, "QCell Energy", "ORGANIZATION", null);

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(organizationId), eq(tenantId)))
                .thenReturn(Optional.of(parentResource));
        when(resourceHierarchyRepository.existsByNameAndParent(eq("United States"), eq(organizationId), eq(tenantId)))
                .thenReturn(true);

        assertThatThrownBy(() -> resourceHierarchyService.createResource(request, tenantId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already exists under this parent");

        verify(resourceHierarchyRepository, never()).save(any());
    }




    @Test
    void createResource_shouldThrowException_whenParentNotFound() {
        CreateResourceRequest request = CreateResourceRequest.builder()
                .resourceName("United States")
                .resourceType("COUNTRY")
                .parentResourceId(organizationId)
                .build();

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(organizationId), eq(tenantId)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> resourceHierarchyService.createResource(request, tenantId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Parent resource not found");

        verify(resourceHierarchyRepository, never()).save(any());
    }

    @Test
    void getResourceById_shouldReturnResource_whenExists() {
        ResourceHierarchy resource = createResourceEntity(organizationId, "QCell Energy", "ORGANIZATION", null);

        when(resourceHierarchyRepository.findByIdAndTenantId(eq(organizationId), eq(tenantId)))
                .thenReturn(Optional.of(resource));

        ResourceHierarchyDTO result = resourceHierarchyService.getResourceById(organizationId, tenantId);

        assertThat(result).isNotNull();
        assertThat(result.getResourceId()).isEqualTo(organizationId);
        assertThat(result.getResourceName()).isEqualTo("QCell Energy");
    }

    @Test
    void getResourceById_shouldThrowException_whenNotFound() {
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(organizationId), eq(tenantId)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> resourceHierarchyService.getResourceById(organizationId, tenantId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Resource not found");
    }

    @Test
    void getAllResources_shouldReturnAllResources_forTenant() {
        List<ResourceHierarchy> resources = Arrays.asList(
                createResourceEntity(organizationId, "QCell Energy", "ORGANIZATION", null),
                createResourceEntity(countryId, "United States", "COUNTRY", organizationId),
                createResourceEntity(siteId, "DFW-01", "SITE", countryId)
        );

        when(resourceHierarchyRepository.findAllByTenantId(eq(tenantId))).thenReturn(resources);

        List<ResourceHierarchyDTO> result = resourceHierarchyService.getAllResources(tenantId);

        assertThat(result).hasSize(3);
        assertThat(result).extracting(ResourceHierarchyDTO::getResourceType)
                .containsExactlyInAnyOrder("ORGANIZATION", "COUNTRY", "SITE");
    }

    @Test
    void getChildren_shouldReturnChildResources_whenParentExists() {
        List<ResourceHierarchy> children = Arrays.asList(
                createResourceEntity(countryId, "United States", "COUNTRY", organizationId),
                createResourceEntity(UUID.randomUUID(), "Germany", "COUNTRY", organizationId)
        );

        when(resourceHierarchyRepository.findChildrenByParentId(eq(organizationId), eq(tenantId)))
                .thenReturn(children);

        List<ResourceHierarchyDTO> result = resourceHierarchyService.getChildren(organizationId, tenantId);

        assertThat(result).hasSize(2);
        assertThat(result).extracting(ResourceHierarchyDTO::getResourceType)
                .containsOnly("COUNTRY");
    }

    @Test
    void updateResource_shouldUpdateResource_whenValid() {
        UpdateResourceRequest request = UpdateResourceRequest.builder()
                .resourceName("QCell Energy Updated")
                .description("Updated description")
                .build();

        ResourceHierarchy existingResource = createResourceEntity(organizationId, "QCell Energy", "ORGANIZATION", null);
        ResourceHierarchy updatedResource = createResourceEntity(organizationId, "QCell Energy Updated", "ORGANIZATION", null);

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(organizationId), eq(tenantId)))
                .thenReturn(Optional.of(existingResource));
        when(resourceHierarchyRepository.save(any(ResourceHierarchy.class))).thenReturn(updatedResource);

        ResourceHierarchyDTO result = resourceHierarchyService.updateResource(organizationId, request, tenantId);

        assertThat(result).isNotNull();
        assertThat(result.getResourceName()).isEqualTo("QCell Energy Updated");

        verify(resourceHierarchyRepository).save(any(ResourceHierarchy.class));
    }

    @Test
    void deleteResource_shouldSoftDeleteResource_whenExists() {
        ResourceHierarchy resource = createResourceEntity(organizationId, "QCell Energy", "ORGANIZATION", null);

        when(securityContextService.getUserEmail()).thenReturn("test@example.com");
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(organizationId), eq(tenantId)))
                .thenReturn(Optional.of(resource));

        resourceHierarchyService.deleteResource(organizationId, tenantId);

        ArgumentCaptor<ResourceHierarchy> captor = ArgumentCaptor.forClass(ResourceHierarchy.class);
        verify(resourceHierarchyRepository).save(captor.capture());

        ResourceHierarchy deletedResource = captor.getValue();
        assertThat(deletedResource.getIsDeleted()).isTrue();
    }

    @Test
    void isDescendantOf_shouldReturnTrue_whenResourceIsDescendant() {
        when(resourceHierarchyRepository.isDescendantOf(eq(deviceId), eq(organizationId), eq(tenantId)))
                .thenReturn(1);

        boolean result = resourceHierarchyService.isDescendantOf(deviceId, organizationId, tenantId);

        assertThat(result).isTrue();
    }

    @Test
    void isDescendantOf_shouldReturnFalse_whenResourceIsNotDescendant() {
        when(resourceHierarchyRepository.isDescendantOf(eq(deviceId), eq(organizationId), eq(tenantId)))
                .thenReturn(0);

        boolean result = resourceHierarchyService.isDescendantOf(deviceId, organizationId, tenantId);

        assertThat(result).isFalse();
    }

    @Test
    void getAllDescendants_shouldReturnAllDescendants_whenResourceHasChildren() {
        List<UUID> descendantIds = Arrays.asList(countryId, siteId, deviceId);
        ResourceHierarchy country = createResourceEntity(countryId, "United States", "COUNTRY", organizationId);
        ResourceHierarchy site = createResourceEntity(siteId, "DFW-01", "SITE", countryId);
        ResourceHierarchy device = createResourceEntity(deviceId, "UPS-01", "DEVICE", siteId);

        when(resourceHierarchyRepository.findAllDescendantIds(eq(organizationId), eq(tenantId)))
                .thenReturn(descendantIds);
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(countryId), eq(tenantId)))
                .thenReturn(Optional.of(country));
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(siteId), eq(tenantId)))
                .thenReturn(Optional.of(site));
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(deviceId), eq(tenantId)))
                .thenReturn(Optional.of(device));

        List<ResourceHierarchyDTO> result = resourceHierarchyService.getAllDescendants(organizationId, tenantId);

        assertThat(result).hasSize(3);
        assertThat(result).extracting(ResourceHierarchyDTO::getResourceId)
                .containsExactlyInAnyOrder(countryId, siteId, deviceId);
    }

    @Test
    void getAllDescendants_shouldReturnEmptyList_whenNoDescendants() {
        when(resourceHierarchyRepository.findAllDescendantIds(eq(deviceId), eq(tenantId)))
                .thenReturn(Collections.emptyList());

        List<ResourceHierarchyDTO> result = resourceHierarchyService.getAllDescendants(deviceId, tenantId);

        assertThat(result).isEmpty();
    }

    private ResourceHierarchy createResourceEntity(UUID resourceId, String name, String type, UUID parentId) {
        ResourceHierarchy resource = new ResourceHierarchy();
        resource.setResourceId(resourceId);
        resource.setResourceName(name);
        resource.setResourceType(type);
        resource.setParentResourceId(parentId);
        resource.setTenantId(tenantId);
        resource.setIsDeleted(false);
        return resource;
    }
}
