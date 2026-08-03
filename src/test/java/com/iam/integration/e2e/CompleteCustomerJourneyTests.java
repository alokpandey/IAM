package com.iam.integration.e2e;

import com.iam.integration.config.IntegrationTestConfig;
import com.iam.integration.config.TokenProvider;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;



import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.*;
import static java.util.concurrent.TimeUnit.SECONDS;

/**
 * qcell
 * tests complete customer lifecycle end-to-end journey
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("Complete Customer Journey E2E Tests")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CompleteCustomerJourneyTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    private static String accessToken;
    private static String customerId;
    private static String testOrgKey;
    private static String testOrgName;
    private static List<String> createdUserIds = new ArrayList<>();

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
    @DisplayName("step 2: create customer")
    void step2_createCustomer() {
        String uniqueId = UUID.randomUUID().toString().substring(0, 8);
        testOrgKey = "E2E" + uniqueId;
        testOrgName = "E2E Test Organization " + uniqueId;

        Response response = given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + accessToken)
                .contentType(ContentType.JSON)
                .body(String.format("""
                    {
                        "organizationKey": "%s",
                        "organizationName": "%s",
                        "isActive": true
                    }
                    """, testOrgKey, testOrgName))
        .when()
                .post("/customers")
        .then()
                .statusCode(201)
                .body("organizationKey", equalTo(testOrgKey))
                .body("organizationName", equalTo(testOrgName))
                .body("isActive", equalTo(true))
                .extract()
                .response();

        customerId = response.jsonPath().getString("tenantId");
    }

    @Test
    @Order(3)
    @DisplayName("step 3: verify customer exists")
    void step3_verifyCustomerExists() {
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + accessToken)
        .when()
                .get("/customers/" + customerId)
        .then()
                .statusCode(200)
                .body("tenantId", equalTo(customerId))
                .body("organizationKey", equalTo(testOrgKey));
    }

    @Test
    @Order(4)
    @DisplayName("step 4: create users in customer tenant")
    void step4_createUsersInTenant() {
        for (int i = 1; i <= 2; i++) {
            String userEmail = "e2e-customer-user" + i + "-" + UUID.randomUUID() + "@heliosexternaldev.onmicrosoft.com";

            Response response = given()
                    .header("Host", apimConfig.hostHeader())
                    .header("Authorization", "Bearer " + accessToken)
                    .contentType(ContentType.JSON)
                    .queryParam("tenantId", customerId)
                    .body(String.format("""
                        {
                            "email": "%s",
                            "displayName": "E2E Customer User %d",
                            "accountEnabled": true
                        }
                        """, userEmail, i))
            .when()
                    .post("/users")
            .then()
                    .statusCode(201)
                    .body("email", equalTo(userEmail))
                    .extract()
                    .response();

            String userId = response.jsonPath().getString("id");
            createdUserIds.add(userId);
        }

        assert createdUserIds.size() == 2 : "should have created 2 users";
    }

    @Test
    @Order(5)
    @DisplayName("step 5: verify users belong to customer tenant")
    void step5_verifyUsersInTenant() {
        var response = given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + accessToken)
                .queryParam("tenantId", customerId)
        .when()
                .get("/users")
        .then()
                .statusCode(200)
                .extract()
                .response();

        List<String> userIds = response.jsonPath().getList("id");
        for (String userId : createdUserIds) {
            assert userIds.contains(userId) : "user " + userId + " should be in tenant";
        }
    }

    @Test
    @Order(6)
    @DisplayName("step 6: update customer organization name")
    void step6_updateCustomer() {
        String updatedName = testOrgName + " Updated";

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + accessToken)
                .contentType(ContentType.JSON)
                .body(String.format("""
                    {
                        "organizationKey": "%s",
                        "organizationName": "%s",
                        "isActive": true
                    }
                    """, testOrgKey, updatedName))
        .when()
                .put("/customers/" + customerId)
        .then()
                .statusCode(200)
                .body("organizationName", equalTo(updatedName));
    }

    @Test
    @Order(7)
    @DisplayName("step 7: deactivate customer")
    void step7_deactivateCustomer() {
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + accessToken)
        .when()
                .delete("/customers/" + customerId)
        .then()
                .statusCode(anyOf(is(200), is(204)));
    }

    @Test
    @Order(8)
    @DisplayName("step 8: cleanup created users")
    void step8_cleanupUsers() {
        for (String userId : createdUserIds) {
            given()
                    .header("Host", apimConfig.hostHeader())
                    .header("Authorization", "Bearer " + accessToken)
                    .queryParam("tenantId", customerId)
            .when()
                    .delete("/users/" + userId)
            .then()
                    .statusCode(anyOf(is(204), is(404)));
        }
    }
}

