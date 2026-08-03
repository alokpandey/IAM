package com.iam.integration.apim;

import com.iam.integration.config.IntegrationTestConfig;
import com.iam.integration.config.TokenProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;



import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * qcell
 * tests apim header handling and cors configuration
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("APIM Header Tests")
class ApimHeaderTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Test
    @DisplayName("should include security headers in response")
    void testSecurityHeaders() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
        .when()
                .get("/customers")
        .then()
                .statusCode(200)
                .header("X-Content-Type-Options", notNullValue());
    }

    @Test
    @DisplayName("should handle custom headers from client")
    void testCustomHeaderPassthrough() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .header("X-Custom-Header", "test-value")
        .when()
                .get("/customers")
        .then()
                .statusCode(200);
    }

    @Test
    @DisplayName("should set correct content-type header")
    void testContentTypeHeader() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
        .when()
                .get("/customers")
        .then()
                .statusCode(200)
                .contentType("application/json");
    }
}

