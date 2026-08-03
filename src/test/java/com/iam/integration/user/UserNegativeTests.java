package com.iam.integration.user;

import com.iam.integration.config.IntegrationTestConfig;
import com.iam.integration.config.TokenProvider;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;



import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * qcell
 * tests negative scenarios and validation for user endpoints
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("User Negative Tests")
class UserNegativeTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Autowired
    private IntegrationTestConfig.TestConfig testConfig;

    @Test
    @DisplayName("should reject creating user with invalid email format")
    void testCreateUserWithInvalidEmail() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .queryParam("tenantId", testConfig.tenantId())
                .body("""
                    {
                        "email": "invalid-email-format",
                        "displayName": "Test User",
                        "accountEnabled": true
                    }
                    """)
        .when()
                .post("/users")
        .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("should reject creating user with missing required fields")
    void testCreateUserWithMissingFields() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .queryParam("tenantId", testConfig.tenantId())
                .body("""
                    {
                        "displayName": "Test User"
                    }
                    """)
        .when()
                .post("/users")
        .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("should return 404 for non-existent user by id")
    void testGetNonExistentUserById() {
        String token = tokenProvider.getServicePrincipalToken();
        String nonExistentId = UUID.randomUUID().toString();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .get("/users/" + nonExistentId)
        .then()
                .statusCode(404);
    }

    @Test
    @DisplayName("should return 404 for non-existent user by email")
    void testGetNonExistentUserByEmail() {
        String token = tokenProvider.getServicePrincipalToken();
        String nonExistentEmail = "nonexistent-" + UUID.randomUUID() + "@heliosexternaldev.onmicrosoft.com";

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .get("/users/email/" + nonExistentEmail)
        .then()
                .statusCode(404);
    }

    @Test
    @DisplayName("should return 404 when updating non-existent user")
    void testUpdateNonExistentUser() {
        String token = tokenProvider.getServicePrincipalToken();
        String nonExistentId = UUID.randomUUID().toString();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .queryParam("tenantId", testConfig.tenantId())
                .body("""
                    {
                        "email": "test@example.com",
                        "displayName": "Test User",
                        "accountEnabled": true
                    }
                    """)
        .when()
                .put("/users/" + nonExistentId)
        .then()
                .statusCode(404);
    }

    @Test
    @DisplayName("should return 404 when deleting non-existent user")
    void testDeleteNonExistentUser() {
        String token = tokenProvider.getServicePrincipalToken();
        String nonExistentId = UUID.randomUUID().toString();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .delete("/users/" + nonExistentId)
        .then()
                .statusCode(404);
    }
}

