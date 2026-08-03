package com.iam.integration.rbac;

import com.iam.dto.*;
import com.iam.entity.*;
import com.iam.repository.*;
import com.iam.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * qcell
 * integration tests for hierarchical rbac system
 * tests complete workflow: assign roles -> get assignments -> authorize -> revoke
 * runs against fabric database with real data
 *
 * to run: mvn test -Dtest=HierarchicalRbacIntegrationTest -Dspring.profiles.active=fabric-test -Dnet.bytebuddy.experimental=true
 */
@SpringBootTest
@Import(TestSecurityConfig.class)
@ActiveProfiles("fabric-test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@Disabled("Requires fabric-test profile with database connection - run manually with -Dspring.profiles.active=fabric-test")
class HierarchicalRbacIntegrationTest {

    @Autowired
    private RoleAssignmentService roleAssignmentService;

    @Autowired
    private OpaAuthorizationService opaAuthorizationService;

    @Autowired
    private ResourceHierarchyService resourceHierarchyService;

    @Autowired
    private RoleService roleService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private ResourceHierarchyRepository resourceHierarchyRepository;

    @Autowired
    private RoleAssignmentRepository roleAssignmentRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @Autowired
    private CustomerRepository customerRepository;

    private static UUID tenantId;
    private static UUID userId;
    private static UUID organizationId;
    private static UUID countryId;
    private static UUID regionId;
    private static UUID siteId;
    private static UUID deviceId;
    private static UUID orgAdminRoleId;
    private static UUID siteAdminRoleId;
    private static UUID deviceOperatorRoleId;
    private static List<UUID> assignmentIds = new ArrayList<>();

    @BeforeAll
    static void setupTestData(@Autowired CustomerRepository customerRepository,
                              @Autowired UserRepository userRepository,
                              @Autowired RoleRepository roleRepository,
                              @Autowired RolePermissionRepository rolePermissionRepository,
                              @Autowired ResourceHierarchyRepository resourceHierarchyRepository) {
        
        // create test tenant
        Customer tenant = Customer.builder()
                .tenantId(UUID.randomUUID())
                .organizationKey("RBAC-TEST-" + System.currentTimeMillis())
                .organizationName("RBAC Integration Test Tenant")
                .isActive(true)
                .isDeleted(false)
                .createdBy("integration-test")
                .updatedBy("integration-test")
                .build();
        customerRepository.save(tenant);
        tenantId = tenant.getTenantId();

        // create test user
        User user = User.builder()
                .userId(UUID.randomUUID())
                .tenantId(tenantId)
                .identityProviderObjectId(UUID.randomUUID())
                .email("rbac-test-user@test.com")
                .displayName("RBAC Test User")
                .identityProviderSyncStatus("SYNCED")
                .accountEnabled(true)
                .isActive(true)
                .isDeleted(false)
                .createdBy("integration-test")
                .updatedBy("integration-test")
                .build();
        userRepository.save(user);
        userId = user.getUserId();

        // create resource hierarchy: organization -> country -> region -> site -> device
        ResourceHierarchy organization = createResource(resourceHierarchyRepository, tenantId, null, 
                "ORGANIZATION", "QCell Energy");
        organizationId = organization.getResourceId();

        ResourceHierarchy country = createResource(resourceHierarchyRepository, tenantId, organizationId, 
                "COUNTRY", "United States");
        countryId = country.getResourceId();

        ResourceHierarchy region = createResource(resourceHierarchyRepository, tenantId, countryId, 
                "REGION", "DFW");
        regionId = region.getResourceId();

        ResourceHierarchy site = createResource(resourceHierarchyRepository, tenantId, regionId, 
                "SITE", "DFW-01");
        siteId = site.getResourceId();

        ResourceHierarchy device = createResource(resourceHierarchyRepository, tenantId, siteId, 
                "DEVICE", "UPS-01");
        deviceId = device.getResourceId();

        // create roles with permissions
        orgAdminRoleId = createRoleWithPermissions(roleRepository, rolePermissionRepository, tenantId,
                "org-admin-test", "[\"ORGANIZATION\"]",
                List.of("organization.read", "organization.write", "country.read", "country.write",
                        "region.read", "region.write", "site.read", "site.write", 
                        "device.read", "device.write", "device.control"));

        siteAdminRoleId = createRoleWithPermissions(roleRepository, rolePermissionRepository, tenantId,
                "site-admin-test", "[\"SITE\"]",
                List.of("site.read", "site.write", "device.read", "device.write", "device.control"));

        deviceOperatorRoleId = createRoleWithPermissions(roleRepository, rolePermissionRepository, tenantId,
                "device-operator-test", "[\"ORGANIZATION\",\"COUNTRY\",\"REGION\",\"SITE\",\"DEVICE\"]",
                List.of("device.read", "device.monitor"));
    }

    private static ResourceHierarchy createResource(ResourceHierarchyRepository repo, UUID tenantId,
                                                   UUID parentId, String type, String name) {
        ResourceHierarchy resource = ResourceHierarchy.builder()
                .resourceId(UUID.randomUUID())
                .tenantId(tenantId)
                .parentResourceId(parentId)
                .resourceType(type)
                .resourceName(name)
                .isActive(true)
                .isDeleted(false)
                .createdBy("integration-test")
                .updatedBy("integration-test")
                .build();
        return repo.save(resource);
    }

    private static UUID createRoleWithPermissions(RoleRepository roleRepo,
                                                 RolePermissionRepository permRepo,
                                                 UUID tenantId, String roleName,
                                                 String applicableScopes, List<String> permissions) {
        Role role = Role.builder()
                .roleId(UUID.randomUUID())
                .tenantId(tenantId)
                .roleName(roleName)
                .description("Test role: " + roleName)
                .applicableScopes(applicableScopes)
                .isSystemRole(false)
                .isActive(true)
                .isDeleted(false)
                .createdBy("integration-test")
                .updatedBy("integration-test")
                .build();
        roleRepo.save(role);

        for (String permission : permissions) {
            RolePermission rolePermission = RolePermission.builder()
                    .rolePermissionId(UUID.randomUUID())
                    .roleId(role.getRoleId())
                    .permissionAction(permission)
                    .isActive(true)
                    .isDeleted(false)
                    .createdBy("integration-test")
                    .updatedBy("integration-test")
                    .build();
            permRepo.save(rolePermission);
        }

        return role.getRoleId();
    }

    @AfterAll
    static void cleanupTestData(@Autowired RoleAssignmentRepository roleAssignmentRepository,
                               @Autowired RolePermissionRepository rolePermissionRepository,
                               @Autowired RoleRepository roleRepository,
                               @Autowired ResourceHierarchyRepository resourceHierarchyRepository,
                               @Autowired UserRepository userRepository,
                               @Autowired CustomerRepository customerRepository) {
        // cleanup in reverse order of creation
        if (tenantId != null) {
            // delete scope assignments
            List<RoleAssignment> assignments = roleAssignmentRepository.findByUserIdAndTenantId(userId, tenantId);
            roleAssignmentRepository.deleteAll(assignments);

            // delete role permissions
            List<RolePermission> permissions = new ArrayList<>();
            permissions.addAll(rolePermissionRepository.findByRoleId(orgAdminRoleId));
            permissions.addAll(rolePermissionRepository.findByRoleId(siteAdminRoleId));
            permissions.addAll(rolePermissionRepository.findByRoleId(deviceOperatorRoleId));
            rolePermissionRepository.deleteAll(permissions);

            // delete roles
            List<Role> roles = new ArrayList<>();
            roleRepository.findById(orgAdminRoleId).ifPresent(roles::add);
            roleRepository.findById(siteAdminRoleId).ifPresent(roles::add);
            roleRepository.findById(deviceOperatorRoleId).ifPresent(roles::add);
            roleRepository.deleteAll(roles);

            // delete resources
            List<ResourceHierarchy> resources = resourceHierarchyRepository.findAllByTenantId(tenantId);
            resourceHierarchyRepository.deleteAll(resources);

            // delete user
            userRepository.findById(userId).ifPresent(userRepository::delete);

            // delete tenant
            customerRepository.deleteById(tenantId);
        }
    }

    @Test
    @Order(1)
    @DisplayName("test 1: assign role at organization level")
    void test1_assignRoleAtOrganizationLevel() {
        AssignRoleRequest request = AssignRoleRequest.builder()
                .userId(userId)
                .roleId(orgAdminRoleId)
                .resourceId(organizationId)
                .build();

        RoleAssignmentDTO assignment = roleAssignmentService.assignRole(request, tenantId);

        assertThat(assignment).isNotNull();
        assertThat(assignment.getUserId()).isEqualTo(userId);
        assertThat(assignment.getRoleId()).isEqualTo(orgAdminRoleId);
        assertThat(assignment.getResourceId()).isEqualTo(organizationId);
        assertThat(assignment.getIsActive()).isTrue();

        assignmentIds.add(assignment.getScopeAssignmentId());
    }

    @Test
    @Order(2)
    @DisplayName("test 2: assign role at site level")
    void test2_assignRoleAtSiteLevel() {
        AssignRoleRequest request = AssignRoleRequest.builder()
                .userId(userId)
                .roleId(siteAdminRoleId)
                .resourceId(siteId)
                .build();

        RoleAssignmentDTO assignment = roleAssignmentService.assignRole(request, tenantId);

        assertThat(assignment).isNotNull();
        assertThat(assignment.getUserId()).isEqualTo(userId);
        assertThat(assignment.getRoleId()).isEqualTo(siteAdminRoleId);
        assertThat(assignment.getResourceId()).isEqualTo(siteId);

        assignmentIds.add(assignment.getScopeAssignmentId());
    }

    @Test
    @Order(3)
    @DisplayName("test 3: assign role at device level")
    void test3_assignRoleAtDeviceLevel() {
        AssignRoleRequest request = AssignRoleRequest.builder()
                .userId(userId)
                .roleId(deviceOperatorRoleId)
                .resourceId(deviceId)
                .build();

        RoleAssignmentDTO assignment = roleAssignmentService.assignRole(request, tenantId);

        assertThat(assignment).isNotNull();
        assignmentIds.add(assignment.getScopeAssignmentId());
    }

    @Test
    @Order(4)
    @DisplayName("test 4: get all user assignments")
    void test4_getUserAssignments() {
        List<RoleAssignmentDTO> assignments = roleAssignmentService.getUserAssignments(userId, tenantId);

        assertThat(assignments).hasSize(3);
        assertThat(assignments).extracting(RoleAssignmentDTO::getUserId)
                .containsOnly(userId);
        assertThat(assignments).extracting(RoleAssignmentDTO::getRoleId)
                .containsExactlyInAnyOrder(orgAdminRoleId, siteAdminRoleId, deviceOperatorRoleId);
    }

    @Test
    @Order(5)
    @DisplayName("test 5: authorize - user has permission on device via org-level assignment")
    void test5_authorizeViaOrganizationAssignment() {
        OpaAuthorizationService.AuthorizationDecision decision =
                opaAuthorizationService.checkAccess(userId, "device.read", deviceId, tenantId);

        assertThat(decision.isAllowed()).isTrue();
        assertThat(decision.getReason()).contains("access granted");
    }

    @Test
    @Order(6)
    @DisplayName("test 6: authorize - user has permission on device via site-level assignment")
    void test6_authorizeViaSiteAssignment() {
        OpaAuthorizationService.AuthorizationDecision decision =
                opaAuthorizationService.checkAccess(userId, "device.control", deviceId, tenantId);

        assertThat(decision.isAllowed()).isTrue();
    }

    @Test
    @Order(7)
    @DisplayName("test 7: authorize - user has permission on device via device-level assignment")
    void test7_authorizeViaDeviceAssignment() {
        OpaAuthorizationService.AuthorizationDecision decision =
                opaAuthorizationService.checkAccess(userId, "device.monitor", deviceId, tenantId);

        assertThat(decision.isAllowed()).isTrue();
    }

    @Test
    @Order(8)
    @DisplayName("test 8: authorize - user does not have permission")
    void test8_authorizeDenied() {
        OpaAuthorizationService.AuthorizationDecision decision =
                opaAuthorizationService.checkAccess(userId, "device.delete", deviceId, tenantId);

        assertThat(decision.isAllowed()).isFalse();
    }

    @Test
    @Order(9)
    @DisplayName("test 9: authorize - hierarchical inheritance from organization to country")
    void test9_authorizeHierarchicalInheritance() {
        OpaAuthorizationService.AuthorizationDecision decision =
                opaAuthorizationService.checkAccess(userId, "country.read", countryId, tenantId);

        assertThat(decision.isAllowed()).isTrue();
    }

    @Test
    @Order(10)
    @DisplayName("test 10: batch authorize - multiple resources")
    void test10_batchAuthorize() {
        List<OpaAuthorizationService.ResourceActionCheck> checks = List.of(
                new OpaAuthorizationService.ResourceActionCheck(deviceId, "device.read"),
                new OpaAuthorizationService.ResourceActionCheck(deviceId, "device.write"),
                new OpaAuthorizationService.ResourceActionCheck(deviceId, "device.delete"),
                new OpaAuthorizationService.ResourceActionCheck(siteId, "site.read"),
                new OpaAuthorizationService.ResourceActionCheck(countryId, "country.write")
        );

        Map<String, OpaAuthorizationService.AuthorizationDecision> results =
                opaAuthorizationService.checkAccessBatch(userId, checks, tenantId);

        assertThat(results).hasSize(5);

        // device.read - allowed via org-admin
        assertThat(results.get(deviceId + ":device.read").isAllowed()).isTrue();

        // device.write - allowed via org-admin or site-admin
        assertThat(results.get(deviceId + ":device.write").isAllowed()).isTrue();

        // device.delete - denied (no permission)
        assertThat(results.get(deviceId + ":device.delete").isAllowed()).isFalse();

        // site.read - allowed via org-admin or site-admin
        assertThat(results.get(siteId + ":site.read").isAllowed()).isTrue();

        // country.write - allowed via org-admin
        assertThat(results.get(countryId + ":country.write").isAllowed()).isTrue();
    }

    @Test
    @Order(11)
    @DisplayName("test 11: update assignment - set expiration")
    void test11_updateAssignment() {
        UUID assignmentId = assignmentIds.get(0);
        LocalDateTime expiresAt = LocalDateTime.now().plusDays(30);

        UpdateRoleAssignmentRequest request = UpdateRoleAssignmentRequest.builder()
                .expiresAt(expiresAt)
                .isActive(true)
                .build();

        RoleAssignmentDTO updated = roleAssignmentService.updateAssignment(assignmentId, request, tenantId);

        assertThat(updated.getExpiresAt()).isNotNull();
        assertThat(updated.getIsActive()).isTrue();
    }

    @Test
    @Order(12)
    @DisplayName("test 12: update assignment - deactivate")
    void test12_deactivateAssignment() {
        UUID assignmentId = assignmentIds.get(1);

        UpdateRoleAssignmentRequest request = UpdateRoleAssignmentRequest.builder()
                .isActive(false)
                .build();

        RoleAssignmentDTO updated = roleAssignmentService.updateAssignment(assignmentId, request, tenantId);

        assertThat(updated.getIsActive()).isFalse();

        // verify authorization is denied after deactivation
        OpaAuthorizationService.AuthorizationDecision decision =
                opaAuthorizationService.checkAccess(userId, "device.control", deviceId, tenantId);

        // should still be allowed via org-admin role
        assertThat(decision.isAllowed()).isTrue();
    }

    @Test
    @Order(13)
    @DisplayName("test 13: revoke assignment")
    void test13_revokeAssignment() {
        UUID assignmentId = assignmentIds.get(2);

        roleAssignmentService.revokeAssignment(assignmentId, tenantId);

        // verify assignment is soft-deleted
        List<RoleAssignmentDTO> assignments = roleAssignmentService.getUserAssignments(userId, tenantId);

        // should have 2 active assignments (one was deactivated, one was revoked)
        assertThat(assignments).hasSizeLessThanOrEqualTo(2);
    }

    @Test
    @Order(14)
    @DisplayName("test 14: complex scenario - multiple assignments at different levels")
    void test14_complexMultiLevelAuthorization() {
        // user has org-admin at organization level
        // this should grant access to all resources in hierarchy

        List<UUID> resourceIds = List.of(organizationId, countryId, regionId, siteId, deviceId);

        for (UUID resourceId : resourceIds) {
            OpaAuthorizationService.AuthorizationDecision decision =
                    opaAuthorizationService.checkAccess(userId, "device.read", resourceId, tenantId);

            assertThat(decision.isAllowed())
                    .as("User should have device.read permission on resource " + resourceId)
                    .isTrue();
        }
    }

    @Test
    @Order(15)
    @DisplayName("test 15: batch authorize with mixed hierarchy levels")
    void test15_batchAuthorizeMixedLevels() {
        List<OpaAuthorizationService.ResourceActionCheck> checks = List.of(
                new OpaAuthorizationService.ResourceActionCheck(organizationId, "organization.read"),
                new OpaAuthorizationService.ResourceActionCheck(countryId, "country.read"),
                new OpaAuthorizationService.ResourceActionCheck(regionId, "region.read"),
                new OpaAuthorizationService.ResourceActionCheck(siteId, "site.read"),
                new OpaAuthorizationService.ResourceActionCheck(deviceId, "device.read")
        );

        Map<String, OpaAuthorizationService.AuthorizationDecision> results =
                opaAuthorizationService.checkAccessBatch(userId, checks, tenantId);

        assertThat(results).hasSize(5);

        // all should be allowed via org-admin role
        assertThat(results.get(organizationId + ":organization.read").isAllowed()).isTrue();
        assertThat(results.get(countryId + ":country.read").isAllowed()).isTrue();
        assertThat(results.get(regionId + ":region.read").isAllowed()).isTrue();
        assertThat(results.get(siteId + ":site.read").isAllowed()).isTrue();
        assertThat(results.get(deviceId + ":device.read").isAllowed()).isTrue();
    }

    @Test
    @Order(16)
    @DisplayName("test 16: get resource assignments")
    void test16_getResourceAssignments() {
        List<RoleAssignmentDTO> assignments = roleAssignmentService.getResourceAssignments(organizationId, tenantId);

        assertThat(assignments).isNotEmpty();
        assertThat(assignments).allMatch(a -> a.getResourceId().equals(organizationId));
    }

    @Test
    @Order(17)
    @DisplayName("test 17: verify hierarchical permission inheritance works correctly")
    void test17_verifyHierarchicalInheritance() {
        // org-admin assigned at organization level should grant permissions on all child resources

        // test on country (1 level down)
        OpaAuthorizationService.AuthorizationDecision countryDecision =
                opaAuthorizationService.checkAccess(userId, "country.write", countryId, tenantId);
        assertThat(countryDecision.isAllowed()).isTrue();

        // test on region (2 levels down)
        OpaAuthorizationService.AuthorizationDecision regionDecision =
                opaAuthorizationService.checkAccess(userId, "region.write", regionId, tenantId);
        assertThat(regionDecision.isAllowed()).isTrue();

        // test on site (3 levels down)
        OpaAuthorizationService.AuthorizationDecision siteDecision =
                opaAuthorizationService.checkAccess(userId, "site.write", siteId, tenantId);
        assertThat(siteDecision.isAllowed()).isTrue();

        // test on device (4 levels down)
        OpaAuthorizationService.AuthorizationDecision deviceDecision =
                opaAuthorizationService.checkAccess(userId, "device.write", deviceId, tenantId);
        assertThat(deviceDecision.isAllowed()).isTrue();
    }
}

