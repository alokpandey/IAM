package com.iam.integration.auth;

import com.iam.integration.config.IntegrationTestConfig;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;



import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * qcell
 * tests POST /auth/token endpoint for service principal token issuance
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("Token Endpoint Tests")
class TokenEndpointTests {

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Value("${azure.ad.client-id}")
    private String clientId;

    @Value("${azure.ad.client-secret}")
    private String clientSecret;

    @Value("${azure.ad.scope}")
    private String scope;

    @Test
    @DisplayName("should issue token with valid client credentials")
    void testGetTokenWithValidCredentials() {
        given()
                .header("Host", apimConfig.hostHeader())
                .contentType(ContentType.JSON)
                .body(String.format("""
                    {
                        "clientId": "%s",
                        "clientSecret": "%s",
                        "scope": "%s"
                    }
                    """, clientId, clientSecret, scope))
        .when()
                .post("/auth/token")
        .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("access_token", notNullValue())
                .body("token_type", equalTo("Bearer"))
                .body("expires_in", greaterThan(0));
    }

    @Test
    @DisplayName("should reject request with invalid client id")
    void testGetTokenWithInvalidClientId() {
        given()
                .header("Host", apimConfig.hostHeader())
                .contentType(ContentType.JSON)
                .body("""
                    {
                        "clientId": "invalid-client-id",
                        "clientSecret": "some-secret",
                        "scope": "api://test/.default"
                    }
                    """)
        .when()
                .post("/auth/token")
        .then()
                .statusCode(anyOf(is(400), is(401)));
    }

    @Test
    @DisplayName("should reject request with invalid client secret")
    void testGetTokenWithInvalidClientSecret() {
        given()
                .header("Host", apimConfig.hostHeader())
                .contentType(ContentType.JSON)
                .body(String.format("""
                    {
                        "clientId": "%s",
                        "clientSecret": "invalid-secret",
                        "scope": "%s"
                    }
                    """, clientId, scope))
        .when()
                .post("/auth/token")
        .then()
                .statusCode(anyOf(is(400), is(401)));
    }

    @Test
    @DisplayName("should reject request with missing required fields")
    void testGetTokenWithMissingFields() {
        given()
                .header("Host", apimConfig.hostHeader())
                .contentType(ContentType.JSON)
                .body("""
                    {
                        "clientId": "some-id"
                    }
                    """)
        .when()
                .post("/auth/token")
        .then()
                .statusCode(400);
    }

    @Test
    @DisplayName("should reject request with empty body")
    void testGetTokenWithEmptyBody() {
        given()
                .header("Host", apimConfig.hostHeader())
                .contentType(ContentType.JSON)
                .body("{}")
        .when()
                .post("/auth/token")
        .then()
                .statusCode(400);
    }
}

