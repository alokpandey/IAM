package com.iam.integration.auth;

import com.iam.integration.config.IntegrationTestConfig;
import com.iam.integration.config.TokenProvider;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;



import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * qcell
 * tests POST /auth/validate endpoint for token validation
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("Token Validation Tests")
class TokenValidationTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Test
    @DisplayName("should validate valid service principal token")
    void testValidateValidServicePrincipalToken() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
        .when()
                .post("/auth/validate")
        .then()
                .statusCode(200)
                .body("valid", equalTo(true))
                .body("tokenType", equalTo("ServicePrincipal"))
                .body("servicePrincipal.id", notNullValue())
                .body("servicePrincipal.roles", notNullValue());
    }

    @Test
    @DisplayName("should reject validation without authorization header")
    void testValidateWithoutAuthorizationHeader() {
        // apim validates tokens before reaching backend, so 401 is expected
        given()
                .header("Host", apimConfig.hostHeader())
                .contentType(ContentType.JSON)
        .when()
                .post("/auth/validate")
        .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("should reject validation with invalid token")
    void testValidateWithInvalidToken() {
        // apim validates tokens before reaching backend, so 401 is expected
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer invalid-token-xyz")
                .contentType(ContentType.JSON)
        .when()
                .post("/auth/validate")
        .then()
                .statusCode(401);
    }

    @Test
    @DisplayName("should reject validation with malformed authorization header")
    void testValidateWithMalformedHeader() {
        // apim validates tokens before reaching backend, so 401 is expected
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "NotBearer token123")
                .contentType(ContentType.JSON)
        .when()
                .post("/auth/validate")
        .then()
                .statusCode(401);
    }
}

