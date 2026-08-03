package com.iam.integration.user;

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
 * tests user query operations - get all, filtering, search
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("User Query Tests")
class UserQueryTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Autowired
    private IntegrationTestConfig.TestConfig testConfig;

    @Test
    @DisplayName("should get all users for tenant")
    void testGetAllUsers() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .get("/users")
        .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("$", instanceOf(java.util.List.class));
    }

    @Test
    @DisplayName("should get all active users only")
    void testGetAllActiveUsers() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .queryParam("tenantId", testConfig.tenantId())
                .queryParam("activeOnly", "true")
        .when()
                .get("/users")
        .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("$", instanceOf(java.util.List.class))
                .body("accountEnabled", everyItem(equalTo(true)));
    }

    @Test
    @DisplayName("should return correct user structure")
    void testUserResponseStructure() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .get("/users")
        .then()
                .statusCode(200)
                .body("[0].id", notNullValue())
                .body("[0].databaseId", notNullValue())
                .body("[0].email", notNullValue());
    }

    @Test
    @DisplayName("should verify id field is database primary key")
    void testIdFieldIsDatabasePrimaryKey() {
        String token = tokenProvider.getServicePrincipalToken();

        var response = given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .queryParam("tenantId", testConfig.tenantId())
        .when()
                .get("/users")
        .then()
                .statusCode(200)
                .extract()
                .response();

        if (response.jsonPath().getList("$").size() > 0) {
            String userId = response.jsonPath().getString("[0].id");
            String databaseId = response.jsonPath().getString("[0].databaseId");
            
            // id and databaseId should be the same (both are database PK)
            assert userId.equals(databaseId) : "id should equal databaseId";
        }
    }
}

