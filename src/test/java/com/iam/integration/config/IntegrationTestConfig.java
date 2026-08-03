package com.iam.integration.config;

import io.restassured.RestAssured;
import io.restassured.config.HttpClientConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.config.SSLConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.PropertySource;
import jakarta.annotation.PostConstruct;

/**
 * qcell
 * base configuration for integration tests
 */
@TestConfiguration
@PropertySource(value = "classpath:application-integration.yml", factory = YamlPropertySourceFactory.class)
@Slf4j
public class IntegrationTestConfig {

    @Value("${apim.base-url}")
    private String apimBaseUrl;

    @Value("${apim.verify-ssl:false}")
    private boolean verifySsl;

    @Value("${test.timeouts.api-call-seconds:10}")
    private int apiCallTimeoutSeconds;

    @PostConstruct
    public void configureRestAssured() {
        log.info("configuring rest assured for integration tests");
        RestAssured.baseURI = apimBaseUrl;

        if (!verifySsl) {
            RestAssured.useRelaxedHTTPSValidation();
        }

        RestAssured.config = RestAssuredConfig.config()
                .httpClient(HttpClientConfig.httpClientConfig()
                        .setParam("http.connection.timeout", apiCallTimeoutSeconds * 1000)
                        .setParam("http.socket.timeout", apiCallTimeoutSeconds * 1000))
                .sslConfig(SSLConfig.sslConfig().relaxedHTTPSValidation());

        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
    }

    @Bean
    public ApimConfig apimConfig(
            @Value("${apim.base-url}") String baseUrl,
            @Value("${apim.host-header}") String hostHeader) {
        return new ApimConfig(baseUrl, hostHeader);
    }

    @Bean
    public TestConfig testConfig(
            @Value("${test.customer.tenant-id}") String tenantId,
            @Value("${test.customer.organization-key}") String organizationKey,
            @Value("${test.customer.organization-name}") String organizationName,
            @Value("${test.cleanup.enabled:true}") boolean cleanupEnabled) {
        return new TestConfig(tenantId, organizationKey, organizationName, cleanupEnabled);
    }

    @Bean
    public TokenProvider tokenProvider(
            @Value("${azure.ad.token-endpoint}") String tokenEndpoint,
            @Value("${azure.ad.client-id}") String clientId,
            @Value("${azure.ad.client-secret}") String clientSecret,
            @Value("${azure.ad.scope}") String scope) {
        return new TokenProvider(tokenEndpoint, clientId, clientSecret, scope);
    }

    public record ApimConfig(String baseUrl, String hostHeader) {}

    public record TestConfig(String tenantId, String organizationKey, String organizationName, boolean cleanupEnabled) {}
}

