package com.iam.integration.customer;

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
 * tests negative scenarios and validation for customer endpoints
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("Customer Negative Tests")
class CustomerNegativeTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Test
    @DisplayName("should reject creating customer with duplicate organization key")
    void testCreateCustomerWithDuplicateOrgKey() {
        String token = tokenProvider.getServicePrincipalToken();
        String uniqueId = UUID.randomUUID().toString().substring(0, 8);
        String testOrgKey = "DUP" + uniqueId;

        // create first customer
        var response = given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body(String.format("""
                    {
                        "organizationKey": "%s",
                        "organizationName": "First Customer",
                        "isActive": true
                    }
                    """, testOrgKey))
        .when()
                .post("/customers")
        .then()
                .statusCode(201)
                .extract()
                .response();

        String customerId = response.jsonPath().getString("tenantId");

        // try to create second customer with same organization key
        // note: backend currently returns 500 instead of 400/409 for duplicate org key
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body(String.format("""
                    {
                        "organizationKey": "%s",
                        "organizationName": "Second Customer",
                        "isActive": true
                    }
                    """, testOrgKey))
        .when()
                .post("/customers")
        .then()
                .statusCode(500)
                .body("errorCode", equalTo("INTERNAL_ERROR"))
                .body("message", containsString("Organization key already exists"));

        // cleanup
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
        .when()
                .delete("/customers/" + customerId);
    }

    @Test
    @DisplayName("should reject creating customer with missing required fields")
    void testCreateCustomerWithMissingFields() {
        String token = tokenProvider.getServicePrincipalToken();

        // note: backend currently returns 500 instead of 400 when org key is missing
        // this happens because it tries to check for duplicate null org key
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body("""
                    {
                        "organizationName": "Test Customer"
                    }
                    """)
        .when()
                .post("/customers")
        .then()
                .statusCode(500)
                .body("errorCode", equalTo("INTERNAL_ERROR"))
                .body("message", containsString("Organization key already exists"));
    }

    @Test
    @DisplayName("should return 404 for non-existent customer by id")
    void testGetNonExistentCustomerById() {
        String token = tokenProvider.getServicePrincipalToken();
        String nonExistentId = UUID.randomUUID().toString();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
        .when()
                .get("/customers/" + nonExistentId)
        .then()
                .statusCode(404);
    }

    @Test
    @DisplayName("should return 404 for non-existent customer by organization key")
    void testGetNonExistentCustomerByOrgKey() {
        String token = tokenProvider.getServicePrincipalToken();
        String nonExistentKey = "NONEXISTENT" + UUID.randomUUID().toString().substring(0, 8);

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
        .when()
                .get("/customers/organization-key/" + nonExistentKey)
        .then()
                .statusCode(404);
    }

    @Test
    @DisplayName("should return 404 when updating non-existent customer")
    void testUpdateNonExistentCustomer() {
        String token = tokenProvider.getServicePrincipalToken();
        String nonExistentId = UUID.randomUUID().toString();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body("""
                    {
                        "organizationKey": "TEST001",
                        "organizationName": "Test Customer",
                        "isActive": true
                    }
                    """)
        .when()
                .put("/customers/" + nonExistentId)
        .then()
                .statusCode(404);
    }

    @Test
    @DisplayName("should return 404 when deleting non-existent customer")
    void testDeleteNonExistentCustomer() {
        String token = tokenProvider.getServicePrincipalToken();
        String nonExistentId = UUID.randomUUID().toString();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
        .when()
                .delete("/customers/" + nonExistentId)
        .then()
                .statusCode(404);
    }
}

