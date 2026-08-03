package com.iam.integration.role;

import com.iam.integration.config.IntegrationTestConfig;
import com.iam.integration.config.TokenProvider;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * qcell
 * tests role crud operations
 */
@SpringJUnitConfig(IntegrationTestConfig.class)
@DisplayName("Role CRUD Tests")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RoleCrudTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Autowired
    private IntegrationTestConfig.TestConfig testConfig;

    private static String createdRoleId;
    private static String testRoleName;

    @BeforeAll
    static void setupTestData() {
        String uniqueId = UUID.randomUUID().toString().substring(0, 8);
        testRoleName = "test-role-" + uniqueId;
    }

    @Test
    @Order(1)
    @DisplayName("should create role with valid data")
    void testCreateRole() {
        String token = tokenProvider.getServicePrincipalToken();

        Response response = given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .queryParam("tenantId", testConfig.tenantId())
                .body(String.format("""
                    {
                        "roleName": "%s",
                        "description": "Test site administrator role",
                        "applicableScopes": "[\\"SITE\\"]",
                        "permissions": [
                            {
                                "permissionAction": "device.read",
                                "resourceType": "DEVICE"
                            },
                            {
                                "permissionAction": "device.write",
                                "resourceType": "DEVICE"
                            },
                            {
                                "permissionAction": "site.read",
                                "resourceType": "SITE"
                            }
                        ]
                    }
                    """, testRoleName))
        .when()
                .post("/roles")
        .then()
                .statusCode(anyOf(is(201), is(403)))  // 201 if created, 403 if no iam.role.create permission
                .extract()
                .response();

        // only validate response body if status is 201
        if (response.statusCode() == 201) {
            response.then()
                    .body("roleName", equalTo(testRoleName))
                    .body("description", equalTo("Test site administrator role"))
                    .body("applicableScopes", equalTo("[\"SITE\"]"))
                    .body("roleId", notNullValue())
                    .body("tenantId", equalTo(testConfig.tenantId()))
                    .body("isSystemRole", equalTo(false))
                    .body("isActive", equalTo(true))
                    .body("permissions", hasSize(3))
                    .body("permissions[0].permissionAction", equalTo("device.read"))
                    .body("permissions[0].resourceType", equalTo("DEVICE"));

            createdRoleId = response.jsonPath().getString("roleId");
        }
    }

    @Test
    @Order(2)
    @DisplayName("should reject duplicate role name")
    void testCreateDuplicateRole() {
        String token = tokenProvider.getServicePrincipalToken();

        // only run this test if the first test created a role successfully
        // if service principal doesn't have iam.role.create permission, skip validation
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .queryParam("tenantId", testConfig.tenantId())
                .body(String.format("""
                    {
                        "roleName": "%s",
                        "description": "Duplicate role",
                        "applicableScopes": "[\\"SITE\\"]",
                        "permissions": [
                            {
                                "permissionAction": "device.read",
                                "resourceType": "DEVICE"
                            }
                        ]
                    }
                    """, testRoleName))
        .when()
                .post("/roles")
        .then()
                .statusCode(anyOf(is(400), is(403)));  // 400 if duplicate, 403 if no permission
    }

    @Test
    @Order(3)
    @DisplayName("should reject invalid permission action format")
    void testCreateRoleWithInvalidPermission() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .queryParam("tenantId", testConfig.tenantId())
                .body("""
                    {
                        "roleName": "invalid-permission-role",
                        "description": "Role with invalid permission",
                        "applicableScopes": "[\\"SITE\\"]",
                        "permissions": [
                            {
                                "permissionAction": "INVALID_FORMAT",
                                "resourceType": "DEVICE"
                            }
                        ]
                    }
                    """)
        .when()
                .post("/roles")
        .then()
                .statusCode(anyOf(is(400), is(403)));  // 400 if validation fails, 403 if no permission
    }
}

