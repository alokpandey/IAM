package com.iam.integration.customer;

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
 * tests customer crud operations
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("Customer CRUD Tests")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CustomerCrudTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    private static String createdCustomerId;
    private static String testOrgKey;
    private static String testOrgName;

    @BeforeAll
    static void setupTestData() {
        String uniqueId = UUID.randomUUID().toString().substring(0, 8);
        testOrgKey = "TEST" + uniqueId;
        testOrgName = "Test Organization " + uniqueId;
    }

    @Test
    @Order(1)
    @DisplayName("should create customer with valid data")
    void testCreateCustomer() {
        String token = tokenProvider.getServicePrincipalToken();

        Response response = given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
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
                .body("tenantId", notNullValue())
                .extract()
                .response();

        createdCustomerId = response.jsonPath().getString("tenantId");
    }

    @Test
    @Order(2)
    @DisplayName("should get customer by id")
    void testGetCustomerById() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
        .when()
                .get("/customers/" + createdCustomerId)
        .then()
                .statusCode(200)
                .body("tenantId", equalTo(createdCustomerId))
                .body("organizationKey", equalTo(testOrgKey));
    }

    @Test
    @Order(3)
    @DisplayName("should get customer by organization key")
    void testGetCustomerByOrganizationKey() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
        .when()
                .get("/customers/code/" + testOrgKey)
        .then()
                .statusCode(200)
                .body("organizationKey", equalTo(testOrgKey));
    }

    @Test
    @Order(4)
    @DisplayName("should update customer")
    void testUpdateCustomer() {
        String token = tokenProvider.getServicePrincipalToken();
        String updatedName = testOrgName + " Updated";

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body(String.format("""
                    {
                        "organizationKey": "%s",
                        "organizationName": "%s",
                        "isActive": true
                    }
                    """, testOrgKey, updatedName))
        .when()
                .put("/customers/" + createdCustomerId)
        .then()
                .statusCode(200)
                .body("organizationName", equalTo(updatedName));
    }

    @Test
    @Order(5)
    @DisplayName("should deactivate customer")
    void testDeactivateCustomer() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
        .when()
                .delete("/customers/" + createdCustomerId)
        .then()
                .statusCode(anyOf(is(200), is(204)));
    }
}

