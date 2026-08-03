/**
 * qcell
 * configuration for microsoft graph api client
 */
package com.qcell.iam.graph.config;

import com.azure.identity.ClientSecretCredential;
import com.azure.identity.ClientSecretCredentialBuilder;
import com.microsoft.graph.serviceclient.GraphServiceClient;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * configures microsoft graph api client with azure ad authentication.
 * provides resilience4j retry and circuit breaker for fault tolerance.
 * 
 * @since 1.0.0
 */
@Slf4j
@Configuration
public class GraphClientConfig {

    @Value("${azure.ad.tenant-id}")
    private String tenantId;

    @Value("${azure.ad.client-id}")
    private String clientId;

    @Value("${azure.ad.client-secret}")
    private String clientSecret;

    @Value("${azure.graph.scopes:https://graph.microsoft.com/.default}")
    private String[] scopes;

    /**
     * creates azure ad credential for client credentials flow.
     * 
     * @return client secret credential
     */
    @Bean
    public ClientSecretCredential clientSecretCredential() {
        log.info("initializing azure ad credential for tenant: {}", tenantId);
        
        return new ClientSecretCredentialBuilder()
                .tenantId(tenantId)
                .clientId(clientId)
                .clientSecret(clientSecret)
                .build();
    }

    /**
     * creates microsoft graph service client.
     *
     * @param credential azure ad credential
     * @return graph service client
     */
    @Bean
    public GraphServiceClient graphServiceClient(ClientSecretCredential credential) {
        log.info("initializing microsoft graph service client");
        log.info("Graph API scopes: {}", String.join(", ", scopes));
        log.info("Tenant ID: {}", tenantId);
        log.info("Client ID: {}", clientId);

        GraphServiceClient client = new GraphServiceClient(credential, scopes);
        log.info("Graph service client initialized successfully");

        return client;
    }

    /**
     * creates retry configuration for graph api calls.
     * retries on transient failures (429, 503, 504).
     *
     * @return retry configuration
     */
    @Bean
    public RetryConfig graphRetryConfig() {
        return RetryConfig.custom()
                .maxAttempts(3)
                .waitDuration(Duration.ofSeconds(2))
                .retryOnException(throwable -> {
                    // retry on rate limiting (429) and server errors (503, 504)
                    String message = throwable.getMessage();
                    if (message != null) {
                        return message.contains("429") || message.contains("503") || message.contains("504");
                    }
                    return false;
                })
                .build();
    }

    /**
     * creates retry registry with graph retry configuration.
     * 
     * @param retryConfig retry configuration
     * @return retry registry
     */
    @Bean
    public RetryRegistry retryRegistry(RetryConfig retryConfig) {
        return RetryRegistry.of(retryConfig);
    }

    /**
     * creates retry instance for graph api operations.
     * 
     * @param retryRegistry retry registry
     * @return retry instance
     */
    @Bean
    public Retry graphRetry(RetryRegistry retryRegistry) {
        Retry retry = retryRegistry.retry("graphApi");
        
        retry.getEventPublisher()
                .onRetry(event -> log.warn("retrying graph api call, attempt: {}, error: {}", 
                        event.getNumberOfRetryAttempts(), 
                        event.getLastThrowable().getMessage()))
                .onSuccess(event -> log.debug("graph api call succeeded after {} attempts", 
                        event.getNumberOfRetryAttempts()));
        
        return retry;
    }

    /**
     * creates circuit breaker configuration for graph api calls.
     * opens circuit after 50% failure rate in 10 calls.
     * 
     * @return circuit breaker configuration
     */
    @Bean
    public CircuitBreakerConfig graphCircuitBreakerConfig() {
        return CircuitBreakerConfig.custom()
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
    }

    /**
     * creates circuit breaker registry with graph configuration.
     * 
     * @param circuitBreakerConfig circuit breaker configuration
     * @return circuit breaker registry
     */
    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry(CircuitBreakerConfig circuitBreakerConfig) {
        return CircuitBreakerRegistry.of(circuitBreakerConfig);
    }

    /**
     * creates circuit breaker instance for graph api operations.
     * 
     * @param circuitBreakerRegistry circuit breaker registry
     * @return circuit breaker instance
     */
    @Bean
    public CircuitBreaker graphCircuitBreaker(CircuitBreakerRegistry circuitBreakerRegistry) {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker("graphApi");
        
        circuitBreaker.getEventPublisher()
                .onStateTransition(event -> log.warn("graph api circuit breaker state changed: {} -> {}", 
                        event.getStateTransition().getFromState(), 
                        event.getStateTransition().getToState()))
                .onError(event -> log.error("graph api circuit breaker error: {}", 
                        event.getThrowable().getMessage()));
        
        return circuitBreaker;
    }
}

