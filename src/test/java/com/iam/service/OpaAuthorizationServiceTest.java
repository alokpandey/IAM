package com.iam.service;

import com.iam.entity.ResourceHierarchy;
import com.iam.entity.Role;
import com.iam.entity.RolePermission;
import com.iam.entity.RoleAssignment;
import com.iam.repository.ResourceHierarchyRepository;
import com.iam.repository.RolePermissionRepository;
import com.iam.repository.RoleAssignmentRepository;
import com.iam.repository.UserGroupRepository;
import com.iam.repository.GroupRoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * qcell
 * unit tests for opa authorization service
 * tests hierarchical permission checking and batch authorization
 */
@ExtendWith(MockitoExtension.class)
class OpaAuthorizationServiceTest {

    @Mock
    private RoleAssignmentRepository roleAssignmentRepository;

    @Mock
    private RolePermissionRepository rolePermissionRepository;

    @Mock
    private ResourceHierarchyRepository resourceHierarchyRepository;

    @Mock
    private UserGroupRepository userGroupRepository;

    @Mock
    private GroupRoleRepository groupRoleRepository;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private OpaAuthorizationService opaAuthorizationService;

    private UUID tenantId;
    private UUID userId;
    private UUID roleId;
    private UUID organizationId;
    private UUID deviceId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        roleId = UUID.randomUUID();
        organizationId = UUID.randomUUID();
        deviceId = UUID.randomUUID();
    }

    @Test
    void checkAccess_shouldAllowAccess_whenUserHasDirectPermission() {
        ResourceHierarchy device = createResource(deviceId, "UPS-01", "DEVICE");
        RoleAssignment assignment = createAssignment(userId, roleId, deviceId);
        assignment.setResource(device);
        assignment.setRole(createRole(roleId, "device-operator"));

        RolePermission permission = createPermission(roleId, "device.read", "DEVICE");

        when(resourceHierarchyRepository.findByIdAndTenantId(eq(deviceId), eq(tenantId)))
                .thenReturn(Optional.of(device));
        when(roleAssignmentRepository.findByUserIdWithRoleAndResource(eq(userId), eq(tenantId)))
                .thenReturn(Collections.singletonList(assignment));
        when(rolePermissionRepository.findActiveByRoleId(eq(roleId)))
                .thenReturn(Collections.singletonList(permission));

        OpaAuthorizationService.AuthorizationDecision decision =
                opaAuthorizationService.checkAccess(userId, "device.read", deviceId, tenantId);

        assertThat(decision.isAllowed()).isTrue();
        assertThat(decision.getReason()).isEqualTo("access granted");
    }

    @Test
    void checkAccess_shouldAllowAccess_whenUserHasHierarchicalPermission() {
        ResourceHierarchy organization = createResource(organizationId, "QCell Energy", "ORGANIZATION");
        ResourceHierarchy device = createResource(deviceId, "UPS-01", "DEVICE");

        RoleAssignment assignment = createAssignment(userId, roleId, organizationId);
        assignment.setResource(organization);
        assignment.setRole(createRole(roleId, "organization-admin"));

        RolePermission permission = createPermission(roleId, "device.read", "DEVICE");

        when(resourceHierarchyRepository.findByIdAndTenantId(eq(deviceId), eq(tenantId)))
                .thenReturn(Optional.of(device));
        when(roleAssignmentRepository.findByUserIdWithRoleAndResource(eq(userId), eq(tenantId)))
                .thenReturn(Collections.singletonList(assignment));
        when(rolePermissionRepository.findActiveByRoleId(eq(roleId)))
                .thenReturn(Collections.singletonList(permission));
        when(resourceHierarchyRepository.isDescendantOf(eq(deviceId), eq(organizationId), eq(tenantId)))
                .thenReturn(1);

        OpaAuthorizationService.AuthorizationDecision decision =
                opaAuthorizationService.checkAccess(userId, "device.read", deviceId, tenantId);

        assertThat(decision.isAllowed()).isTrue();
        assertThat(decision.getReason()).isEqualTo("access granted");
    }

    @Test
    void checkAccess_shouldDenyAccess_whenUserHasNoAssignments() {
        ResourceHierarchy device = createResource(deviceId, "UPS-01", "DEVICE");

        when(resourceHierarchyRepository.findByIdAndTenantId(eq(deviceId), eq(tenantId)))
                .thenReturn(Optional.of(device));
        when(roleAssignmentRepository.findByUserIdWithRoleAndResource(eq(userId), eq(tenantId)))
                .thenReturn(Collections.emptyList());

        OpaAuthorizationService.AuthorizationDecision decision =
                opaAuthorizationService.checkAccess(userId, "device.read", deviceId, tenantId);

        assertThat(decision.isAllowed()).isFalse();
        assertThat(decision.getReason()).isEqualTo("user has no role assignments");
    }

    @Test
    void checkAccess_shouldDenyAccess_whenAssignmentIsInactive() {
        ResourceHierarchy device = createResource(deviceId, "UPS-01", "DEVICE");
        RoleAssignment assignment = createAssignment(userId, roleId, deviceId);
        assignment.setResource(device);
        assignment.setRole(createRole(roleId, "device-operator"));
        assignment.setIsActive(false);

        when(resourceHierarchyRepository.findByIdAndTenantId(eq(deviceId), eq(tenantId)))
                .thenReturn(Optional.of(device));
        when(roleAssignmentRepository.findByUserIdWithRoleAndResource(eq(userId), eq(tenantId)))
                .thenReturn(Collections.singletonList(assignment));

        OpaAuthorizationService.AuthorizationDecision decision =
                opaAuthorizationService.checkAccess(userId, "device.read", deviceId, tenantId);

        assertThat(decision.isAllowed()).isFalse();
        assertThat(decision.getReason()).isEqualTo("all user assignments are inactive or expired");
    }

    @Test
    void checkAccess_shouldDenyAccess_whenResourceNotInScope() {
        UUID siteId = UUID.randomUUID();
        ResourceHierarchy site = createResource(siteId, "DFW-01", "SITE");
        ResourceHierarchy device = createResource(deviceId, "UPS-01", "DEVICE");

        RoleAssignment assignment = createAssignment(userId, roleId, siteId);
        assignment.setResource(site);
        assignment.setRole(createRole(roleId, "site-admin"));

        when(resourceHierarchyRepository.findByIdAndTenantId(eq(deviceId), eq(tenantId)))
                .thenReturn(Optional.of(device));
        when(roleAssignmentRepository.findByUserIdWithRoleAndResource(eq(userId), eq(tenantId)))
                .thenReturn(Collections.singletonList(assignment));
        when(resourceHierarchyRepository.isDescendantOf(eq(deviceId), eq(siteId), eq(tenantId)))
                .thenReturn(0);

        OpaAuthorizationService.AuthorizationDecision decision =
                opaAuthorizationService.checkAccess(userId, "device.read", deviceId, tenantId);

        assertThat(decision.isAllowed()).isFalse();
        assertThat(decision.getReason()).contains("do not have the required permission");
    }

    @Test
    void checkAccess_shouldDenyAccess_whenRoleLacksPermission() {
        ResourceHierarchy device = createResource(deviceId, "UPS-01", "DEVICE");
        RoleAssignment assignment = createAssignment(userId, roleId, deviceId);
        assignment.setResource(device);
        assignment.setRole(createRole(roleId, "device-viewer"));

        RolePermission permission = createPermission(roleId, "device.read", "DEVICE");

        when(resourceHierarchyRepository.findByIdAndTenantId(eq(deviceId), eq(tenantId)))
                .thenReturn(Optional.of(device));
        when(roleAssignmentRepository.findByUserIdWithRoleAndResource(eq(userId), eq(tenantId)))
                .thenReturn(Collections.singletonList(assignment));
        when(rolePermissionRepository.findActiveByRoleId(eq(roleId)))
                .thenReturn(Collections.singletonList(permission));

        OpaAuthorizationService.AuthorizationDecision decision =
                opaAuthorizationService.checkAccess(userId, "device.control", deviceId, tenantId);

        assertThat(decision.isAllowed()).isFalse();
        assertThat(decision.getReason()).contains("do not have the required permission");
    }

    @Test
    void checkAccess_shouldAllowAccess_whenWildcardPermission() {
        ResourceHierarchy device = createResource(deviceId, "UPS-01", "DEVICE");
        RoleAssignment assignment = createAssignment(userId, roleId, deviceId);
        assignment.setResource(device);
        assignment.setRole(createRole(roleId, "device-admin"));

        RolePermission permission = createPermission(roleId, "device.*", "DEVICE");

        when(resourceHierarchyRepository.findByIdAndTenantId(eq(deviceId), eq(tenantId)))
                .thenReturn(Optional.of(device));
        when(roleAssignmentRepository.findByUserIdWithRoleAndResource(eq(userId), eq(tenantId)))
                .thenReturn(Collections.singletonList(assignment));
        when(rolePermissionRepository.findActiveByRoleId(eq(roleId)))
                .thenReturn(Collections.singletonList(permission));

        OpaAuthorizationService.AuthorizationDecision decision =
                opaAuthorizationService.checkAccess(userId, "device.control", deviceId, tenantId);

        assertThat(decision.isAllowed()).isTrue();
        assertThat(decision.getReason()).isEqualTo("access granted");
    }

    @Test
    void checkAccessBatch_shouldCheckMultipleResources_efficiently() {
        UUID device2Id = UUID.randomUUID();
        ResourceHierarchy organization = createResource(organizationId, "QCell Energy", "ORGANIZATION");
        ResourceHierarchy device1 = createResource(deviceId, "UPS-01", "DEVICE");
        ResourceHierarchy device2 = createResource(device2Id, "PDU-01", "DEVICE");

        RoleAssignment assignment = createAssignment(userId, roleId, organizationId);
        assignment.setResource(organization);
        assignment.setRole(createRole(roleId, "organization-admin"));

        RolePermission readPermission = createPermission(roleId, "device.read", "DEVICE");
        RolePermission controlPermission = createPermission(roleId, "device.control", "DEVICE");

        when(roleAssignmentRepository.findByUserIdWithRoleAndResource(eq(userId), eq(tenantId)))
                .thenReturn(Collections.singletonList(assignment));
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(deviceId), eq(tenantId)))
                .thenReturn(Optional.of(device1));
        when(resourceHierarchyRepository.findByIdAndTenantId(eq(device2Id), eq(tenantId)))
                .thenReturn(Optional.of(device2));
        when(rolePermissionRepository.findActiveByRoleId(eq(roleId)))
                .thenReturn(Arrays.asList(readPermission, controlPermission));
        when(resourceHierarchyRepository.isDescendantOf(eq(deviceId), eq(organizationId), eq(tenantId)))
                .thenReturn(1);
        when(resourceHierarchyRepository.isDescendantOf(eq(device2Id), eq(organizationId), eq(tenantId)))
                .thenReturn(1);

        List<OpaAuthorizationService.ResourceActionCheck> checks = Arrays.asList(
                new OpaAuthorizationService.ResourceActionCheck(deviceId, "device.read"),
                new OpaAuthorizationService.ResourceActionCheck(device2Id, "device.control")
        );

        Map<String, OpaAuthorizationService.AuthorizationDecision> results =
                opaAuthorizationService.checkAccessBatch(userId, checks, tenantId);

        assertThat(results).hasSize(2);
        assertThat(results.get(deviceId + ":device.read").isAllowed()).isTrue();
        assertThat(results.get(device2Id + ":device.control").isAllowed()).isTrue();
    }

    @Test
    void checkAccessBatch_shouldReturnAllDenied_whenNoAssignments() {
        when(roleAssignmentRepository.findByUserIdWithRoleAndResource(eq(userId), eq(tenantId)))
                .thenReturn(Collections.emptyList());

        List<OpaAuthorizationService.ResourceActionCheck> checks = Arrays.asList(
                new OpaAuthorizationService.ResourceActionCheck(deviceId, "device.read"),
                new OpaAuthorizationService.ResourceActionCheck(organizationId, "site.write")
        );

        Map<String, OpaAuthorizationService.AuthorizationDecision> results =
                opaAuthorizationService.checkAccessBatch(userId, checks, tenantId);

        assertThat(results).hasSize(2);
        assertThat(results.get(deviceId + ":device.read").isAllowed()).isFalse();
        assertThat(results.get(organizationId + ":site.write").isAllowed()).isFalse();
        assertThat(results.get(deviceId + ":device.read").getReason()).contains("no role assignments");
    }

    private ResourceHierarchy createResource(UUID id, String name, String type) {
        ResourceHierarchy resource = new ResourceHierarchy();
        resource.setResourceId(id);
        resource.setResourceName(name);
        resource.setResourceType(type);
        resource.setTenantId(tenantId);
        resource.setIsDeleted(false);
        return resource;
    }

    private RoleAssignment createAssignment(UUID userId, UUID roleId, UUID resourceId) {
        RoleAssignment assignment = new RoleAssignment();
        assignment.setScopeAssignmentId(UUID.randomUUID());
        assignment.setUserId(userId);
        assignment.setRoleId(roleId);
        assignment.setResourceId(resourceId);
        assignment.setTenantId(tenantId);
        assignment.setIsActive(true);
        assignment.setIsDeleted(false);
        return assignment;
    }

    private Role createRole(UUID roleId, String roleName) {
        Role role = new Role();
        role.setRoleId(roleId);
        role.setRoleName(roleName);
        role.setTenantId(tenantId);
        role.setIsDeleted(false);
        return role;
    }

    private RolePermission createPermission(UUID roleId, String action, String resourceType) {
        RolePermission permission = new RolePermission();
        permission.setRolePermissionId(UUID.randomUUID());
        permission.setRoleId(roleId);
        permission.setPermissionAction(action);
        permission.setResourceType(resourceType);
        permission.setTenantId(tenantId);
        permission.setIsDeleted(false);
        return permission;
    }
}
