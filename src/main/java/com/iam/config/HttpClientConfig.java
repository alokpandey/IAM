/*
 * qcell
 */
package com.iam.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.core5.util.Timeout;

import java.time.Duration;

/**
 * configures http client with connection pooling and timeouts.
 * provides a shared RestTemplate bean for making external HTTP calls.
 * 
 * connection pool settings:
 * - max total connections: 100
 * - max connections per route: 20
 * - connection timeout: 10 seconds
 * - read timeout: 30 seconds
 * 
 * @since 1.0.0
 */
@Slf4j
@Configuration
public class HttpClientConfig {

    /**
     * creates a pooled http client with proper timeout configuration.
     * 
     * @return configured rest template
     */
    @Bean
    public RestTemplate restTemplate() {
        log.info("configuring pooled http client");

        // create connection pool manager with timeouts
        PoolingHttpClientConnectionManager connectionManager = new PoolingHttpClientConnectionManager();
        connectionManager.setMaxTotal(100);  // max total connections
        connectionManager.setDefaultMaxPerRoute(20);  // max connections per route

        // create http client with connection pool and timeouts
        CloseableHttpClient httpClient = HttpClients.custom()
                .setConnectionManager(connectionManager)
                .setConnectionManagerShared(true)
                .setDefaultRequestConfig(org.apache.hc.client5.http.config.RequestConfig.custom()
                        .setConnectionRequestTimeout(Timeout.ofSeconds(10))
                        .setResponseTimeout(Timeout.ofSeconds(30))
                        .build())
                .build();

        // create request factory
        HttpComponentsClientHttpRequestFactory requestFactory =
                new HttpComponentsClientHttpRequestFactory(httpClient);

        // create rest template with configured factory
        RestTemplate restTemplate = new RestTemplate(requestFactory);

        log.info("http client configured with connection pooling (max: 100, per-route: 20)");

        return restTemplate;
    }
}

