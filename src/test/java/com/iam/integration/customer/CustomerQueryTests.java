package com.iam.integration.customer;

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
 * tests customer query operations
 */
@SpringJUnitConfig(IntegrationTestConfig.class)


@DisplayName("Customer Query Tests")
class CustomerQueryTests {

    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private IntegrationTestConfig.ApimConfig apimConfig;

    @Test
    @DisplayName("should get all customers")
    void testGetAllCustomers() {
        String token = tokenProvider.getServicePrincipalToken();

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
    @DisplayName("should get all active customers only")
    void testGetAllActiveCustomers() {
        String token = tokenProvider.getServicePrincipalToken();

        given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
                .queryParam("activeOnly", "true")
        .when()
                .get("/customers")
        .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("isActive", everyItem(equalTo(true)));
    }

    @Test
    @DisplayName("should return correct customer structure")
    void testCustomerResponseStructure() {
        String token = tokenProvider.getServicePrincipalToken();

        var response = given()
                .header("Host", apimConfig.hostHeader())
                .header("Authorization", "Bearer " + token)
        .when()
                .get("/customers")
        .then()
                .statusCode(200)
                .extract()
                .response();

        if (response.jsonPath().getList("$").size() > 0) {
            response.then()
                    .body("[0].tenantId", notNullValue())
                    .body("[0].organizationKey", notNullValue())
                    .body("[0].organizationName", notNullValue());
        }
    }
}

