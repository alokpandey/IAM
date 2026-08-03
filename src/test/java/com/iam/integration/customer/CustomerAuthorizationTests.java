package com.iam.integration.customer;

import com.iam.integration.config.IntegrationTestConfig;
import com.iam.integration.config.TokenProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;



import static io.restassured.RestAssured.given;

/**
 * qcell
 * tests role-based authorization for customer endpoints
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("Customer Authorization Tests")
class CustomerAuthorizationTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Test
    @DisplayName("should allow customer.read role to get customers")
    void testCustomerReadRoleCanGetCustomers() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
        .when()
                .get("/customers")
        .then()
                .statusCode(200);
    }

    @Test
    @DisplayName("should reject request without authorization header")
    void testNoAuthorizationHeader() {
        given()
                .header("Host", apimConfig.hostHeader())
        .when()
                .get("/customers")
        .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("should reject request with invalid token")
    void testInvalidToken() {
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer invalid-token")
        .when()
                .get("/customers")
        .then()
                .statusCode(401);
    }
}

