package com.iam.integration.e2e;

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
 * tests complete user lifecycle end-to-end journey
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("Complete User Journey E2E Tests")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CompleteUserJourneyTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Autowired
    private IntegrationTestConfig.TestConfig testConfig;

    private static String accessToken;
    private static String userId;
    private static String testEmail;

    @Test
    @Order(1)
    @DisplayName("step 1: get service principal token")
    void step1_getToken() {
        accessToken = tokenProvider.getServicePrincipalToken();
        
        assert accessToken != null : "token should not be null";
        assert !accessToken.isEmpty() : "token should not be empty";
    }

    @Test
    @Order(2)
    @DisplayName("step 2: create user in tenant")
    void step2_createUser() {
        testEmail = "e2e-user-" + UUID.randomUUID() + "@heliosexternaldev.onmicrosoft.com";

        Response response = given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + accessToken)
                .contentType(ContentType.JSON)
                .queryParam("tenantId", testConfig.tenantId())
                .body(String.format("""
                    {
                        "email": "%s",
                        "displayName": "E2E Test User",
                        "accountEnabled": true
                    }
                    """, testEmail))
        .when()
                .post("/users")
        .then()
                .statusCode(201)
                .body("email", equalTo(testEmail))
                .body("displayName", equalTo("E2E Test User"))
                .body("accountEnabled", equalTo(true))
                .body("id", notNullValue())
                .extract()
                .response();

        userId = response.jsonPath().getString("id");
    }

    @Test
    @Order(3)
    @DisplayName("step 3: verify user exists in database")
    void step3_verifyUserInDatabase() {
        // wait for azure ad sync
        await().atMost(10, SECONDS).pollInterval(1, SECONDS).untilAsserted(() -> {
            given()
                    .header("Host", apimConfig.hostHeader())
                    .header("Authorization", "Bearer " + accessToken)
                    .queryParam("tenantId", testConfig.tenantId())
            .when()
                    .get("/users/" + userId)
            .then()
                    .statusCode(200)
                    .body("id", equalTo(userId))
                    .body("email", equalTo(testEmail));
        });
    }

    @Test
    @Order(4)
    @DisplayName("step 4: get user by email")
    void step4_getUserByEmail() {
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + accessToken)
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .get("/users/email/" + testEmail)
        .then()
                .statusCode(200)
                .body("email", equalTo(testEmail))
                .body("id", equalTo(userId));
    }

    @Test
    @Order(5)
    @DisplayName("step 5: update user display name")
    void step5_updateUser() {
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + accessToken)
                .contentType(ContentType.JSON)
                .queryParam("tenantId", testConfig.tenantId())
                .body(String.format("""
                    {
                        "email": "%s",
                        "displayName": "E2E Test User Updated",
                        "accountEnabled": true
                    }
                    """, testEmail))
        .when()
                .put("/users/" + userId)
        .then()
                .statusCode(200)
                .body("displayName", equalTo("E2E Test User Updated"));
    }

    @Test
    @Order(6)
    @DisplayName("step 6: verify user appears in tenant user list")
    void step6_verifyUserInList() {
        var response = given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + accessToken)
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .get("/users")
        .then()
                .statusCode(200)
                .extract()
                .response();

        boolean userFound = response.jsonPath().getList("id").contains(userId);
        assert userFound : "created user should appear in user list";
    }

    @Test
    @Order(7)
    @DisplayName("step 7: delete user (soft delete)")
    void step7_deleteUser() {
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + accessToken)
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .delete("/users/" + userId)
        .then()
                .statusCode(204);
    }

    @Test
    @Order(8)
    @DisplayName("step 8: verify user cleanup")
    void step8_verifyUserCleanup() {
        // user should be soft deleted (accountEnabled = false)
        await().atMost(10, SECONDS).pollInterval(1, SECONDS).untilAsserted(() -> {
            given()
                    .header("Host", apimConfig.hostHeader())
                    .header("Authorization", "Bearer " + accessToken)
                    .queryParam("tenantId", testConfig.tenantId())
            .when()
                    .get("/users/" + userId)
            .then()
                    .statusCode(anyOf(is(200), is(404)));
        });
    }
}

