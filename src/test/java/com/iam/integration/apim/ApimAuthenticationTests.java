package com.iam.integration.apim;

import com.iam.integration.config.IntegrationTestConfig;
import com.iam.integration.config.TokenProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;



import static io.restassured.RestAssured.given;

/**
 * qcell
 * tests apim authentication and authorization policies
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("APIM Authentication Tests")
class ApimAuthenticationTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Test
    @DisplayName("should reject requests without Authorization header")
    void testMissingAuthorizationHeader() {
        given()
                .header("Host", apimConfig.hostHeader())
        .when()
                .get("/customers")
        .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("should reject requests with invalid token")
    void testInvalidToken() {
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer invalid-token-12345")
        .when()
                .get("/customers")
        .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("should reject requests with malformed Authorization header")
    void testMalformedAuthorizationHeader() {
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "InvalidFormat token123")
        .when()
                .get("/customers")
        .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("should accept requests with valid token")
    void testValidToken() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
        .when()
                .get("/customers")
        .then()
                .statusCode(200);
    }
}

