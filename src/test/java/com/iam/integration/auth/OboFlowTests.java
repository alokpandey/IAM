package com.iam.integration.auth;

import com.iam.integration.config.IntegrationTestConfig;
import com.iam.integration.config.TokenProvider;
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
 * tests POST /auth/token/obo endpoint for on-behalf-of flow
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("On-Behalf-Of Flow Tests")
class OboFlowTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Value("${azure.ad.client-id}")
    private String clientId;

    @Value("${azure.ad.client-secret}")
    private String clientSecret;

    @Test
    @DisplayName("should reject OBO request with service principal token")
    void testOboWithServicePrincipalToken() {
        String spToken = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .contentType(ContentType.JSON)
                .body(String.format("""
                    {
                        "userToken": "%s",
                        "clientId": "%s",
                        "clientSecret": "%s",
                        "scope": "api://downstream-service/.default"
                    }
                    """, spToken, clientId, clientSecret))
        .when()
                .post("/auth/token/obo")
        .then()
                .statusCode(anyOf(is(400), is(401)));
    }

    @Test
    @DisplayName("should reject OBO request with invalid user token")
    void testOboWithInvalidUserToken() {
        given()
                .header("Host", apimConfig.hostHeader())
                .contentType(ContentType.JSON)
                .body(String.format("""
                    {
                        "userToken": "invalid-user-token",
                        "clientId": "%s",
                        "clientSecret": "%s",
                        "scope": "api://downstream-service/.default"
                    }
                    """, clientId, clientSecret))
        .when()
                .post("/auth/token/obo")
        .then()
                .statusCode(anyOf(is(400), is(401)));
    }

    @Test
    @DisplayName("should reject OBO request with missing required fields")
    void testOboWithMissingFields() {
        String spToken = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + spToken)
                .contentType(ContentType.JSON)
                .body("""
                    {
                        "userToken": "some-token"
                    }
                    """)
        .when()
                .post("/auth/token/obo")
        .then()
                .statusCode(anyOf(is(400), is(401))); // 401 if auth fails first, 400 if validation fails first
    }
}

