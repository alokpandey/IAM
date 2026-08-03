package com.iam.integration.config;

import io.restassured.http.ContentType;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static io.restassured.RestAssured.given;

/**
 * qcell
 * provides azure ad tokens for integration tests
 */
@Slf4j
public class TokenProvider {

    private final String tokenEndpoint;
    private final String clientId;
    private final String clientSecret;
    private final String scope;

    private String cachedToken;
    private Instant tokenExpiry;

    public TokenProvider(String tokenEndpoint, String clientId, String clientSecret, String scope) {
        this.tokenEndpoint = tokenEndpoint;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.scope = scope;
    }

    public String getServicePrincipalToken() {
        if (cachedToken != null && tokenExpiry != null && Instant.now().isBefore(tokenExpiry)) {
            log.debug("using cached token");
            return cachedToken;
        }

        log.info("requesting new token from azure ad");

        Map<String, String> formParams = new HashMap<>();
        formParams.put("client_id", clientId);
        formParams.put("client_secret", clientSecret);
        formParams.put("scope", scope);
        formParams.put("grant_type", "client_credentials");

        var response = given()
                .contentType(ContentType.URLENC)
                .formParams(formParams)
                .when()
                .post(tokenEndpoint)
                .then()
                .statusCode(200)
                .extract()
                .response();

        cachedToken = response.jsonPath().getString("access_token");
        int expiresIn = response.jsonPath().getInt("expires_in");
        tokenExpiry = Instant.now().plusSeconds(expiresIn - 60);

        log.info("token obtained, expires in {} seconds", expiresIn);
        return cachedToken;
    }

    public void invalidateCache() {
        cachedToken = null;
        tokenExpiry = null;
    }
}

