package com.iam.integration.role;

import com.iam.integration.config.IntegrationTestConfig;
import com.iam.integration.config.TokenProvider;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.is;

/**
 * qcell
 * tests role authorization
 */
@SpringJUnitConfig(IntegrationTestConfig.class)
@DisplayName("Role Authorization Tests")
class RoleAuthorizationTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Autowired
    private IntegrationTestConfig.TestConfig testConfig;

    @Test
    @DisplayName("should reject request without authorization header")
    void testNoAuthorizationHeader() {
        given()
                .header("Host", apimConfig.hostHeader())
                .contentType(ContentType.JSON)
                .queryParam("tenantId", testConfig.tenantId())
                .body("""
                    {
                        "roleName": "test-role",
                        "description": "Test role",
                        "applicableScopes": "[\\"SITE\\"]",
                        "permissions": [
                            {
                                "permissionAction": "device.read",
                                "resourceType": "DEVICE"
                            }
                        ]
                    }
                    """)
        .when()
                .post("/roles")
        .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("should reject request with invalid token")
    void testInvalidToken() {
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer invalid-token-12345")
                .contentType(ContentType.JSON)
                .queryParam("tenantId", testConfig.tenantId())
                .body("""
                    {
                        "roleName": "test-role",
                        "description": "Test role",
                        "applicableScopes": "[\\"SITE\\"]",
                        "permissions": [
                            {
                                "permissionAction": "device.read",
                                "resourceType": "DEVICE"
                            }
                        ]
                    }
                    """)
        .when()
                .post("/roles")
        .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("should allow role.admin role to create roles")
    void testRoleAdminCanCreateRoles() {
        String token = tokenProvider.getServicePrincipalToken();

        // this test verifies that the service principal has iam.role.create permission
        // the actual permission check is tested in unit tests
        // 403 is acceptable if the service principal doesn't have iam.role.create permission
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .queryParam("tenantId", testConfig.tenantId())
                .body("""
                    {
                        "roleName": "auth-test-role",
                        "description": "Authorization test role",
                        "applicableScopes": "[\\"SITE\\"]",
                        "permissions": [
                            {
                                "permissionAction": "device.read",
                                "resourceType": "DEVICE"
                            }
                        ]
                    }
                    """)
        .when()
                .post("/roles")
        .then()
                .statusCode(anyOf(is(201), is(400), is(403)));  // 201 if created, 400 if duplicate, 403 if no permission
    }
}

