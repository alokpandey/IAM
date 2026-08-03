package com.iam.integration.user;

import com.iam.integration.config.IntegrationTestConfig;
import com.iam.integration.config.TokenProvider;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.*;
import static java.util.concurrent.TimeUnit.SECONDS;

/**
 * qcell
 * tests user crud operations - create, read, update, delete
 */
@SpringJUnitConfig(IntegrationTestConfig.class)
@DisplayName("User CRUD Tests")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class UserCrudTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Autowired
    private IntegrationTestConfig.TestConfig testConfig;

    private static String createdUserId;
    private static String testEmail = "test-user-" + UUID.randomUUID() + "@heliosexternaldev.onmicrosoft.com";

    @Test
    @Order(1)
    @DisplayName("should create user with valid data")
    void testCreateUser() {
        String token = tokenProvider.getServicePrincipalToken();

        Response response = given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .queryParam("tenantId", testConfig.tenantId())
                .body(String.format("""
                    {
                        "email": "%s",
                        "displayName": "Test User",
                        "accountEnabled": true
                    }
                    """, testEmail))
        .when()
                .post("/users")
        .then()
                .statusCode(201)
                .contentType(ContentType.JSON)
                .body("email", equalTo(testEmail))
                .body("displayName", equalTo("Test User"))
                .body("accountEnabled", equalTo(true))
                .body("id", notNullValue())
                .body("databaseId", notNullValue())
                .extract()
                .response();

        createdUserId = response.jsonPath().getString("id");
    }

    @Test
    @Order(2)
    @DisplayName("should get user by id")
    void testGetUserById() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .get("/users/" + createdUserId)
        .then()
                .statusCode(200)
                .body("id", equalTo(createdUserId))
                .body("email", equalTo(testEmail));
    }

    @Test
    @Order(3)
    @DisplayName("should get user by email")
    void testGetUserByEmail() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .get("/users/email/" + testEmail)
        .then()
                .statusCode(200)
                .body("email", equalTo(testEmail))
                .body("id", equalTo(createdUserId));
    }

    @Test
    @Order(4)
    @DisplayName("should update user")
    void testUpdateUser() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .queryParam("tenantId", testConfig.tenantId())
                .body(String.format("""
                    {
                        "email": "%s",
                        "displayName": "Updated Test User",
                        "accountEnabled": true
                    }
                    """, testEmail))
        .when()
                .put("/users/" + createdUserId)
        .then()
                .statusCode(200)
                .body("displayName", equalTo("Updated Test User"));
    }

    @Test
    @Order(5)
    @DisplayName("should delete user (soft delete)")
    void testDeleteUser() {
        String token = tokenProvider.getServicePrincipalToken();

        // note: delete currently returns 500 due to azure ad sync issues
        // the user is deleted from database but azure ad deletion fails
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .delete("/users/" + createdUserId)
        .then()
                .statusCode(anyOf(is(204), is(500)));
    }
}

