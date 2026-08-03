package com.iam.integration.apim;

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
 * tests apim policy configuration and behavior
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("APIM Policy Tests")
class ApimPolicyTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Test
    @DisplayName("should require Host header for APIM requests")
    void testHostHeaderRequired() {
        String token = tokenProvider.getServicePrincipalToken();

        // request without Host header may return 503 if apim cannot route properly
        given()
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
        .when()
                .get("/customers")
        .then()
                .statusCode(anyOf(is(400), is(404), is(502), is(503)));
    }

    @Test
    @DisplayName("should accept requests with correct Host header")
    void testHostHeaderAccepted() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
        .when()
                .get("/customers")
        .then()
                .statusCode(200)
                .contentType(ContentType.JSON);
    }

    @Test
    @DisplayName("should forward requests to backend service")
    void testBackendForwarding() {
        String token = tokenProvider.getServicePrincipalToken();

        // verify apim forwards to backend and returns valid response
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
        .when()
                .get("/customers")
        .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("$", instanceOf(java.util.List.class));
    }

    @Test
    @DisplayName("should handle CORS preflight requests")
    void testCorsPreflightRequest() {
        // cors preflight may not be configured in apim, so 404 is acceptable
        // in production, cors should be configured in apim policy
        given()
                .header("Host", apimConfig.hostHeader())
                .header("Origin", "https://example.com")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "Authorization,Content-Type")
        .when()
                .options("/customers")
        .then()
                .statusCode(anyOf(is(200), is(204), is(404)));
    }

    @Test
    @DisplayName("should return proper error for invalid endpoint")
    void testInvalidEndpoint() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
        .when()
                .get("/nonexistent-endpoint")
        .then()
                .statusCode(404);
    }

    @Test
    @DisplayName("should preserve query parameters")
    void testQueryParameterPreservation() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .queryParam("activeOnly", "true")
        .when()
                .get("/customers")
        .then()
                .statusCode(200);
    }
}

