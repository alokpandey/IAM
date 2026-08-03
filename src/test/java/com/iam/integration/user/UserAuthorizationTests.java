package com.iam.integration.user;

import com.iam.integration.config.IntegrationTestConfig;
import com.iam.integration.config.TokenProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;



import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.is;

/**
 * qcell
 * tests role-based authorization for user endpoints
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("User Authorization Tests")
class UserAuthorizationTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Autowired
    private IntegrationTestConfig.TestConfig testConfig;

    @Test
    @DisplayName("should allow user.read role to get users")
    void testUserReadRoleCanGetUsers() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .get("/users")
        .then()
                .statusCode(200);
    }

    @Test
    @DisplayName("should reject request without authorization header")
    void testNoAuthorizationHeader() {
        given()
                .header("Host", apimConfig.hostHeader())
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .get("/users")
        .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("should reject request with invalid token")
    void testInvalidToken() {
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer invalid-token")
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .get("/users")
        .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("should require tenantId parameter for service principal")
    void testRequireTenantIdParameter() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                // no tenantId parameter
        .when()
                .get("/users")
        .then()
                .statusCode(anyOf(is(400), is(500)));
    }
}

